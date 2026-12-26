package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the breakpoint (size) axis in [ServeWeb]: a component documented at several screen sizes
 * shows one landing card (its first declared size), with the others reachable from the viewer's
 * subtree like a state or props variant (see wear-m3-catalog#41).
 */
val ServeWebBreakpointFoldTest by testSuite {
  testFixture {
    object {
      /** `AlertDialog` at all five sizes with its three button arrangements — 15 renders. */
      val alertDialog = sizes.flatMapIndexed { i, size ->
        listOf("default", "edge-button", "no-buttons").mapIndexed { j, state ->
          render("alertdialog", "AlertDialog", state, size, order = i * 3 + j)
        }
      }

      /** A second, stateless component at the same five sizes — 5 renders. */
      val openOnPhone = sizes.mapIndexed { i, size ->
        render("openonphonedialog", "OpenOnPhoneDialog", "default", size, order = 100 + i)
      }

      val catalog = alertDialog + openOnPhone
    }
  }
    .asContextForEach {
      test("the grid folds a component's other breakpoints into its one card") {
        val html = ServeWeb.landingPage("wear-m3-catalog", catalog, token = "t", basePath = "/wear")

        assertEquals(
          2,
          Regex("class=\"cp-card\"").findAll(html).count(),
          "one card per component, not one per breakpoint",
        )
        assertTrue(
          html.contains("alertdialog__ideal__default__192dp"),
          "the first declared breakpoint is the card",
        )
        for (size in sizes.drop(1)) {
          assertFalse(
            html.contains("alertdialog__ideal__default__$size"),
            "$size is folded out of the grid",
          )
        }
      }

      test("the nav tree names each component once") {
        val html = ServeWeb.landingPage("wear-m3-catalog", catalog, token = "t", basePath = "/wear")

        val rows =
          Regex(
              "class=\"cp-tree-component cp-tree-link\"[^>]*>(?:<img[^>]*>)?<span class=\"cp-tree-label\">([^<]*)<",
            )
            .findAll(html)
            .map { it.groupValues[1] }
            .toList()
        assertEquals(
          listOf("Alert Dialog", "Open On Phone Dialog"),
          rows,
          "the tree lists each component once, not once per breakpoint",
        )
      }

      test("the viewer offers every other breakpoint in one hop") {
        val html =
          ServeWeb.viewerPage(
            alertDialog.first(),
            token = "t",
            basePath = "/wear",
            siblings = catalog,
          )
        val nav = html.substringAfter("class=\"cp-tree cp-axes-tree\"").substringBefore("</nav>")

        for (size in sizes.drop(1)) {
          assertTrue(
            nav.contains("/wear/p/alertdialog__ideal__default__$size"),
            "the size switcher links $size",
          )
        }
        assertTrue(
          nav.contains(">240dp<"),
          "a size row is labelled with the catalog's own size name",
        )
      }

      test("a size row holds the state fixed") {
        val noButtons = alertDialog.first { it.id == "alertdialog__ideal__no-buttons__192dp" }
        val html =
          ServeWeb.viewerPage(noButtons, token = "t", basePath = "/wear", siblings = catalog)
        val nav = html.substringAfter("class=\"cp-tree cp-axes-tree\"").substringBefore("</nav>")

        assertTrue(
          nav.contains("/wear/p/alertdialog__ideal__no-buttons__204dp"),
          "from `no-buttons` the size axis walks `no-buttons`",
        )
        assertFalse(
          nav.contains("/wear/p/alertdialog__ideal__default__204dp"),
          "a size row never also resets the state",
        )
      }

      test("a drawer row points at the prebaked thumbnail lane when the preview has one") {
        // Drawer rows (~40px thumbnails) use the grid's `?thumb=<hash>` lane — an immutable,
        // ETagged,
        // downscaled copy served from memory — rather than the full-resolution render.
        val html =
          ServeWeb.viewerPage(
            alertDialog.first(),
            token = "t",
            basePath = "/wear",
            siblings = catalog,
            navThumbHash = { id -> "hash-${id.take(4)}" },
          )
        val drawer = html.substringAfter("<ul class=\"cp-nav-list\"").substringBefore("</ul>")
        val thumbs =
          Regex("<img class=\"cp-nav-thumb\"[^>]*src=\"([^\"]*)\"")
            .findAll(drawer)
            .map { it.groupValues[1] }
            .toList()

        assertTrue(thumbs.isNotEmpty(), "the drawer draws a thumbnail per row")
        assertTrue(
          thumbs.all { it.contains("thumb=hash-") },
          "every row rides the prebaked lane: $thumbs",
        )
        // The hash is appended to the row's own URL, as the grid's `renderSrc` does.
        assertTrue(
          thumbs.all { it.startsWith("/wear/render/") && it.contains(".png?") },
          "the thumbnail is the row's own render URL with a parameter added: $thumbs",
        )
      }

      test("a drawer row keeps the plain render when no thumbnail is baked") {
        // A preview with no locally baked pixels yet keeps the full render; the thumbnail lane must
        // never be mandatory.
        val html =
          ServeWeb.viewerPage(
            alertDialog.first(),
            token = "t",
            basePath = "/wear",
            siblings = catalog,
            navThumbHash = { null },
          )
        val drawer = html.substringAfter("<ul class=\"cp-nav-list\"").substringBefore("</ul>")

        assertTrue(drawer.contains("<img class=\"cp-nav-thumb\""), "the row still draws an image")
        assertFalse(drawer.contains("thumb="), "with nothing baked there is no thumbnail to name")
      }

      test("the viewer's component drawer names each component once") {
        val html =
          ServeWeb.viewerPage(
            alertDialog.first(),
            token = "t",
            basePath = "/wear",
            siblings = catalog,
          )
        val drawer = html.substringAfter("<ul class=\"cp-nav-list\"").substringBefore("</ul>")

        val rows =
          Regex("class=\"cp-nav-name\">([^<]*)<").findAll(drawer).map { it.groupValues[1] }.toList()
        assertEquals(
          listOf("Open On Phone Dialog"),
          rows,
          "the drawer lists each OTHER component once, not once per breakpoint",
        )
        assertTrue(
          drawer.contains("/wear/p/openonphonedialog__ideal__default__192dp"),
          "the entry links the component's first declared breakpoint",
        )
        for (size in sizes.drop(1)) {
          assertFalse(
            drawer.contains("openonphonedialog__ideal__default__$size"),
            "$size is folded out of the drawer",
          )
        }
      }

      test("the command palette offers each component once") {
        val entries = ServeWeb.componentSearchEntries(catalog)

        assertEquals(
          listOf("Alert Dialog", "Open On Phone Dialog"),
          entries.map { it.label },
          "the palette offers a component once, not once per breakpoint",
        )
        assertEquals(
          listOf("alertdialog__ideal__default__192dp", "openonphonedialog__ideal__default__192dp"),
          entries.map { it.previewId },
          "each entry points at the component's first declared breakpoint",
        )
      }

      test("a lane whose only render is at a non-primary size keeps it") {
        // A sparse theme × size product (light at one size, dark only at another): each lane
        // resolves
        // its own primary, so both renders survive.
        val sparse =
          listOf(
            ServePreview(
              id = "sparsedialog__ideal__default__192dp__light",
              label = "sparsedialog__ideal__default__192dp__light",
              componentId = "SparseDialog",
              state = "default",
              size = "192dp",
              theme = "light",
              section = "Containment",
              catalogOrder = 0,
            ),
            ServePreview(
              id = "sparsedialog__ideal__default__240dp__dark",
              label = "sparsedialog__ideal__default__240dp__dark",
              componentId = "SparseDialog",
              state = "default",
              size = "240dp",
              theme = "dark",
              section = "Containment",
              catalogOrder = 1,
            ),
          )

        val html = ServeWeb.landingPage("sparse", sparse, token = "t", basePath = "/sparse")
        assertTrue(
          html.contains("sparsedialog__ideal__default__192dp__light"),
          "the light lane's only render is on the grid",
        )
        assertTrue(
          html.contains("sparsedialog__ideal__default__240dp__dark"),
          "the dark lane's only render is not folded away with nothing to reach it from",
        )

        assertEquals(
          listOf(
            "sparsedialog__ideal__default__192dp__light",
            "sparsedialog__ideal__default__240dp__dark",
          ),
          ServeWeb.componentSearchEntries(sparse).map { it.previewId },
          "the palette keeps a representative for each lane",
        )
        // …and they are named apart (the id-token vocabulary has no entry for `192dp`).
        assertEquals(
          listOf("Sparse Dialog · 192dp", "Sparse Dialog · 240dp"),
          ServeWeb.componentSearchEntries(sparse).map { it.label },
          "a retained lane entry is qualified by the catalog's own size name",
        )
      }

      test("the drawer names a sparse component once, in the theme being viewed") {
        // Two survivors of one component with different size tokens can't be paired, so the drawer
        // must
        // dedupe after the lane pick or list it twice.
        val sparse =
          listOf(
            ServePreview(
              id = "sparsedialog__ideal__default__192dp__light",
              label = "sparsedialog__ideal__default__192dp__light",
              componentId = "SparseDialog",
              state = "default",
              size = "192dp",
              theme = "light",
              section = "Containment",
              catalogOrder = 0,
            ),
            ServePreview(
              id = "sparsedialog__ideal__default__240dp__dark",
              label = "sparsedialog__ideal__default__240dp__dark",
              componentId = "SparseDialog",
              state = "default",
              size = "240dp",
              theme = "dark",
              section = "Containment",
              catalogOrder = 1,
            ),
            ServePreview(
              id = "timetext__ideal__default__192dp__dark",
              label = "timetext__ideal__default__192dp__dark",
              componentId = "TimeText",
              state = "default",
              size = "192dp",
              theme = "dark",
              section = "Text",
              catalogOrder = 2,
            ),
          )

        val html =
          ServeWeb.viewerPage(
            sparse.last(),
            token = "t",
            basePath = "/sparse",
            siblings = sparse,
          )
        val drawer = html.substringAfter("<ul class=\"cp-nav-list\"").substringBefore("</ul>")
        val rows =
          Regex("class=\"cp-nav-name\">([^<]*)<").findAll(drawer).map { it.groupValues[1] }.toList()

        assertEquals(
          1,
          rows.count { it == "Sparse Dialog" },
          "the sparse component gets ONE drawer row, not one per surviving lane",
        )
        assertTrue(
          drawer.contains("/sparse/p/sparsedialog__ideal__default__240dp__dark"),
          "and it is the row in the dark theme the viewer is showing",
        )
        assertFalse(
          drawer.contains("sparsedialog__ideal__default__192dp__light"),
          "not the light render, which would walk the reader out of the current theme",
        )
      }

      test("lanes that disagree on breakpoint order still fold to one card") {
        // Lanes enumerating breakpoints in different orders: the component-wide primary wins in
        // every
        // lane that has it, so a full product still publishes one card.
        val interleaved =
          listOf(
            ServePreview(
              id = "orderdialog__ideal__default__192dp__light",
              label = "orderdialog__ideal__default__192dp__light",
              componentId = "OrderDialog",
              state = "default",
              size = "192dp",
              theme = "light",
              section = "Containment",
              catalogOrder = 0,
            ),
            ServePreview(
              id = "orderdialog__ideal__default__240dp__dark",
              label = "orderdialog__ideal__default__240dp__dark",
              componentId = "OrderDialog",
              state = "default",
              size = "240dp",
              theme = "dark",
              section = "Containment",
              catalogOrder = 1,
            ),
            ServePreview(
              id = "orderdialog__ideal__default__240dp__light",
              label = "orderdialog__ideal__default__240dp__light",
              componentId = "OrderDialog",
              state = "default",
              size = "240dp",
              theme = "light",
              section = "Containment",
              catalogOrder = 2,
            ),
            ServePreview(
              id = "orderdialog__ideal__default__192dp__dark",
              label = "orderdialog__ideal__default__192dp__dark",
              componentId = "OrderDialog",
              state = "default",
              size = "192dp",
              theme = "dark",
              section = "Containment",
              catalogOrder = 3,
            ),
          )

        val html = ServeWeb.landingPage("order", interleaved, token = "t", basePath = "/order")

        assertEquals(
          1,
          Regex("class=\"cp-card\"").findAll(html).count(),
          "both lanes fold onto the component-wide primary, so it is one card",
        )
        for (id in
          listOf(
            "orderdialog__ideal__default__240dp__light",
            "orderdialog__ideal__default__240dp__dark",
          )) {
          assertFalse(html.contains(id), "$id is the non-primary breakpoint and folds")
        }
      }

      test("a breakpoint named light or dark is not mistaken for a theme") {
        // `breakpoints[].size` is arbitrary and may be spelled `light`; the lane comes from
        // declared
        // metadata only, never the flattened id.
        val oddlyNamed =
          listOf("light", "dark").mapIndexed { i, size ->
            ServePreview(
              id = "moodboard__ideal__default__$size",
              label = "moodboard__ideal__default__$size",
              componentId = "Moodboard",
              state = "default",
              size = size,
              section = "Containment",
              catalogOrder = i,
            )
          }

        val html = ServeWeb.landingPage("odd", oddlyNamed, token = "t", basePath = "/odd")

        assertEquals(
          1,
          Regex("class=\"cp-card\"").findAll(html).count(),
          "one card — the second size is a breakpoint, not a theme to swap to",
        )
        assertTrue(
          html.contains("moodboard__ideal__default__light"),
          "drawn at its first declared size",
        )
      }

      test("a full theme by size product still folds to one card") {
        // The guard above must not weaken the ordinary case: both lanes resolve the SAME primary,
        // so
        // every other breakpoint folds exactly as it did before.
        val full = sizes.flatMapIndexed { i, size ->
          listOf("light", "dark").map { theme ->
            ServePreview(
              id = "fulldialog__ideal__default__${size}__$theme",
              label = "fulldialog__ideal__default__${size}__$theme",
              componentId = "FullDialog",
              state = "default",
              size = size,
              theme = theme,
              section = "Containment",
              catalogOrder = i,
            )
          }
        }

        val html = ServeWeb.landingPage("full", full, token = "t", basePath = "/full")

        assertEquals(
          1,
          Regex("class=\"cp-card\"").findAll(html).count(),
          "one card, with its light/dark pair swapped in place",
        )
        for (size in sizes.drop(1)) {
          assertFalse(html.contains("fulldialog__ideal__default__${size}__"), "$size is folded out")
        }
      }

      test("the viewer prints the component's caption, and the drawer offers it on hover") {
        val captioned = catalog.map {
          if (it.componentId == "AlertDialog") it.copy(caption = "A decision the app needs.")
          else it
        }
        val html =
          ServeWeb.viewerPage(
            captioned.first { it.id == "openonphonedialog__ideal__default__192dp" },
            token = "t",
            basePath = "/wear",
            siblings = captioned,
          )

        // Its own caption is absent — OpenOnPhoneDialog authors none — so the line is simply not
        // there
        // rather than an empty paragraph reserving space.
        assertFalse(
          html.contains("cp-preview-caption"),
          "a captionless component prints no caption",
        )
        // …and the captioned sibling offers its caption as the drawer row's tooltip, where the id
        // used
        // to be the only thing on offer.
        val drawer = html.substringAfter("<ul class=\"cp-nav-list\"").substringBefore("</ul>")
        assertTrue(
          drawer.contains("title=\"A decision the app needs.\""),
          "the drawer row's tooltip is the component's caption",
        )

        val onCaptioned =
          ServeWeb.viewerPage(
            captioned.first { it.id == "alertdialog__ideal__default__192dp" },
            token = "t",
            basePath = "/wear",
            siblings = captioned,
          )
        assertTrue(
          onCaptioned.contains("<p class=\"cp-preview-caption\">A decision the app needs.</p>"),
          "the viewer prints the caption under the component's name",
        )
      }

      test("a live-only preview carries its component's caption") {
        // A wholly-deferred component never reaches `components[]`, so its caption comes from the
        // deferred record.
        val liveOnly =
          ServePreview(
            id = "livedialog__ideal__default__192dp",
            label = "livedialog__ideal__default__192dp",
            componentId = "LiveDialog",
            state = "default",
            size = "192dp",
            section = "Containment",
            catalogOrder = 0,
            caption = "Rendered on demand, and it says so.",
          )

        val html =
          ServeWeb.viewerPage(
            liveOnly,
            token = "t",
            basePath = "/wear",
            siblings = listOf(liveOnly),
          )

        assertTrue(
          html.contains("<p class=\"cp-preview-caption\">Rendered on demand, and it says so.</p>"),
          "a live-only preview prints its caption like any other",
        )
      }

      test("a catalog that declares no sizes keeps a card per render") {
        // Without breakpoint metadata (pre-breakpoint exports), folding on id alone would strand
        // renders, so each stays its own card.
        val untagged = openOnPhone.map { it.copy(size = null) }
        val html = ServeWeb.landingPage("legacy", untagged, token = "t", basePath = "/legacy")

        assertEquals(
          sizes.size,
          Regex("class=\"cp-card\"").findAll(html).count(),
          "without declared sizes every render stays a card of its own",
        )
      }
    }
}

/**
 * One render of a full-screen component at a declared breakpoint; sectioned, because the tabbed
 * landing tree is only built for an authored inventory.
 */
private fun render(slug: String, componentId: String, state: String, size: String, order: Int) =
  ServePreview(
    id = "${slug}__ideal__${state}__${size}",
    label = "${slug}__ideal__${state}__${size}",
    componentId = componentId,
    state = state,
    size = size,
    section = "Containment",
    group = "Dialogs",
    catalogOrder = order,
  )

/** The five kit sizes, smallest first, in the order the spec's `breakpoints` declares them. */
private val sizes = listOf("192dp", "204dp", "216dp", "225dp", "240dp")
