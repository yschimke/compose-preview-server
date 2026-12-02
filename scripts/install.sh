#!/usr/bin/env bash
# Installs the compose-preview-server command line from this repository's GitHub releases, and
# nothing else: no agent skills, no other tools.
#
#   curl -fsSL https://raw.githubusercontent.com/yschimke/compose-preview-server/main/scripts/install.sh | bash
#   curl -fsSL …/install.sh | bash -s -- 3.211.0       # a given release instead of the newest
#
# The release's `compose-preview-server-<version>.tar.gz` is unpacked into
# ${COMPOSE_PREVIEW_SERVER_HOME:-${XDG_DATA_HOME:-~/.local/share}/compose-preview-server}/<version>/,
# `current` is pointed at it, and ~/.local/bin/compose-preview-server links to
# `current/bin/compose-preview-server`. Older versions are removed once the new one is in place.
#
# Needs curl, tar and Java 17+ to run the server.
set -euo pipefail

REPO="yschimke/compose-preview-server"
HOME_DIR="${COMPOSE_PREVIEW_SERVER_HOME:-${XDG_DATA_HOME:-$HOME/.local/share}/compose-preview-server}"
BIN_DIR="${COMPOSE_PREVIEW_SERVER_BIN_DIR:-$HOME/.local/bin}"
VERSION="${1:-}"

say() { printf '==> %s\n' "$*" >&2; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }

command -v curl >/dev/null || die "curl is required"
command -v tar >/dev/null || die "tar is required"

if [[ -z "$VERSION" ]]; then
  # The newest published release: GitHub redirects releases/latest to its tag.
  latest="$(curl -fsSLo /dev/null -w '%{url_effective}' "https://github.com/$REPO/releases/latest")" \
    || die "could not reach github.com to find the newest release"
  VERSION="${latest##*/}"
fi
VERSION="${VERSION#v}"
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+([.-].+)?$ ]] || die "not a release version: '$VERSION'"

target="$HOME_DIR/$VERSION"
if [[ -x "$target/bin/compose-preview-server" ]]; then
  say "compose-preview-server $VERSION is already installed"
else
  asset="compose-preview-server-$VERSION.tar.gz"
  url="https://github.com/$REPO/releases/download/v$VERSION/$asset"
  tmp="$(mktemp -d)"
  trap 'rm -rf "$tmp"' EXIT
  say "downloading $url"
  curl -fSL --progress-bar -o "$tmp/$asset" "$url" || die "no $asset in release v$VERSION"
  mkdir -p "$tmp/unpacked"
  tar -xzf "$tmp/$asset" -C "$tmp/unpacked"
  unpacked="$(find "$tmp/unpacked" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
  [[ -x "$unpacked/bin/compose-preview-server" ]] || die "$asset has no bin/compose-preview-server"
  mkdir -p "$HOME_DIR"
  rm -rf "$target"
  mv "$unpacked" "$target"
fi

ln -sfn "$VERSION" "$HOME_DIR/current"
mkdir -p "$BIN_DIR"
ln -sfn "$HOME_DIR/current/bin/compose-preview-server" "$BIN_DIR/compose-preview-server"

# Keep only the version just installed.
for old in "$HOME_DIR"/*/; do
  old="${old%/}"
  [[ "$(basename "$old")" == "$VERSION" || "$(basename "$old")" == current ]] && continue
  [[ -x "$old/bin/compose-preview-server" ]] && rm -rf "$old"
done

say "installed compose-preview-server $VERSION: $BIN_DIR/compose-preview-server"
case ":$PATH:" in
  *":$BIN_DIR:"*) ;;
  *)
    say "add $BIN_DIR to your PATH (or invoke $BIN_DIR/compose-preview-server directly in non-interactive shells):"
    say "  export PATH=\"$BIN_DIR:\$PATH\""
    ;;
esac
