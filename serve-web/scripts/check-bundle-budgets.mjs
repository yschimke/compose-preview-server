// Pins the browser cost of each representative server surface. The budgets include every generated
// asset that page needs for its controls, not CSS or the small site-wide chrome/keyboard scripts.

import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { gzipSync } from "node:zlib";

const here = dirname(fileURLToPath(import.meta.url));
const assets = resolve(
    here,
    "../../server/src/main/resources/ee/schimke/composeai/cli/serve/assets",
);
const runtime = "vue-runtime.js";
const pages = {
    catalog: [runtime, "catalog-components.js"],
    "compare wall": [runtime, "compare-components.js", "format-compare.js"],
    "focused comparison": [
        runtime,
        "compare-components.js",
        "format-compare.js",
        "known-differences.js",
    ],
    "design page": [runtime, "design-components.js", "format-compare.js"],
    parity: [
        runtime,
        "parity-components.js",
        "format-compare.js",
        "known-differences.js",
    ],
    viewer: [runtime, "viewer-components.js", "format-compare.js", "viewer.js"],
    // Not a page: what the viewer's "On phone" popover fetches on first open (`viewer/phoneQr.ts`).
    // Lazy so the viewer above does not carry it; pinned so the encoder stays the small one it is.
    "phone QR (lazy)": ["qr-code.js"],
    // Three.js is intentionally isolated: only a preview carrying a scene pays this additional
    // WebGL/WebXR runtime, while every ordinary viewer remains under the existing budget.
    "spatial viewer": [runtime, "viewer-components.js", "spatial-view.js"],
};
const limits = {
    catalog: 30_000,
    "compare wall": 50_000,
    "focused comparison": 70_000,
    "design page": 44_000,
    parity: 52_000,
    // 68_000 until the resting comparison chips learned to score the current preview's Figma and
    // paired-catalog sources, and the variant strip learned to fit visible ink rather than unlike
    // transparent canvases. Measured at 68_217 gzip bytes: +217 over the former ceiling, while
    // avoiding the expensive version of the feature (eagerly scoring every strip row). Raised by
    // the usual 2 kB step so the next small viewer fix does not become another budget edit.
    //
    // 70_000 until the spec lane's eyedropper became a loupe with content-aware alignment (#830).
    // Measured at 70_272 gzip bytes: +1_837 over the previous build, of which the magnifier and
    // the matched-box arithmetic are new code and none is a new dependency — `annotate/match.ts`
    // was already on this page for the typography overlay. Raised by the usual 2 kB step over the
    // former ceiling. `viewer-components.js` is also two thirds of the spatial viewer's bundle, so
    // that page absorbed the same increase; see its own note below.
    //
    // 72_000 until the export bar learned Share link / Share PNG on a touchscreen
    // (`viewer/webShare.ts`), which is the phone's way to hand a preview on. Measured at 72_324
    // gzip bytes: +621 over the previous build, all of it that module, and it rides in the
    // viewer bundle rather than a lazy chunk because every entry here is a classic script. Raised
    // by the usual 2 kB step over the former ceiling.
    //
    // 74_000 until the stage learned an 8dp grid overlay (`viewer/gridOverlay.ts`, G). Measured at
    // 74_143 gzip bytes: +800 over the previous build, all of it that module and its wiring — the
    // overlay is painted by CSS gradients, and the bytes are the measuring: the snapshot or live
    // canvas it lies over, the full-screen letterbox, and the density a picked Device (or a
    // full-page scroll render) implies. Raised by the usual 2 kB step over the former ceiling.
    // Measured at 76_315 gzip bytes with the shared Vue runtime; 100 kB leaves room for
    // small viewer changes while still catching a substantial bundle increase.
    viewer: 100_000,
    // 180_000 until the report form's body writer learned to fill a locator's `overrides:` from
    // live viewer state (#5000). That put `fillOverrides` and the classification read-back into
    // `viewer-components.js`, which this page carries for its report affordance: measured at
    // +192 gzip bytes, against 57 bytes of headroom. Raised by 2_000 rather than to the new
    // measurement, so the next small change to a shared report control is not another budget edit.
    //
    // 182_000 until `three` v0.186.0 (#615), which is upstream weight rather than anything this
    // repository authored: measured at 183_832 gzip bytes, 1_832 over. Raised by the same 2_000
    // step over the measurement, for the same reason. This page is the only one carrying the
    // WebGL/WebXR runtime, so it absorbs a renderer bump the other six never feel — splitting the
    // spatial surface into its own artifact is the way that stops being true.
    //
    // 186_000 until the spec lane's loupe (#830). It fits — 185_905 gzip — but only just, because
    // this page carries `viewer-components.js` and therefore the whole of a change made for the
    // viewer's comparison lane, a surface it does not itself show. Ninety-five bytes of headroom is
    // not a signal, it is a tripwire that the next unrelated edit to any shared viewer control
    // springs, in a page whose own bundle nobody touched. Raised by the usual 2 kB step so the
    // ceiling goes on meaning what it says.
    //
    // 188_000 until the opt-in Wear panes (`components/WearPanes.ts`), which the viewer carries in
    // `viewer-components.js` so its stage can show them: measured at 188_554 gzip bytes, +1_021
    // over the previous build (all of it that module) against 467 bytes of headroom. The panes are
    // CSS around the existing PNG and add no dependency. Raised by the usual 2 kB step.
    //
    // 190_000 until `three` v0.188.0 (#2304), which is upstream weight rather than anything this
    // repository authored: measured at 191_893 gzip bytes on CI (191_191 locally), 1_893 over.
    // Raised by the usual 2 kB step over the measurement, for the same reason.
    "spatial viewer": 194_000,
    "phone QR (lazy)": 4_000,
};

const gzipBytes = new Map();
for (const names of Object.values(pages)) {
    for (const name of names) {
        if (!gzipBytes.has(name)) {
            gzipBytes.set(
                name,
                gzipSync(readFileSync(resolve(assets, name)), { level: 9 })
                    .length,
            );
        }
    }
}

let failed = false;
console.log("\nserve-web page bundles (gzip):");
for (const [page, names] of Object.entries(pages)) {
    const bytes = names.reduce((sum, name) => sum + gzipBytes.get(name), 0);
    const limit = limits[page];
    const status = bytes <= limit ? "ok" : "OVER";
    console.log(
        `${page.padEnd(20)} ${String(bytes).padStart(7)} / ${String(limit).padStart(7)} bytes  ${status}`,
    );
    failed ||= bytes > limit;
}

if (failed) {
    console.error(
        "\nA page bundle exceeded its budget. Split or trim the responsible surface, or update the " +
            "budget with measured justification.",
    );
    process.exit(1);
}
