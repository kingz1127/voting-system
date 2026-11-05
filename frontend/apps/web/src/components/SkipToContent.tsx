/**
 * Standard "Skip to content" link. Visible only on keyboard focus.
 *
 * WCAG 2.4.1 (Bypass Blocks) — Level A. Every page in the app has a
 * `<main id="main">` so this link has a real destination.
 */
export function SkipToContent() {
  return (
    <a
      href="#main"
      className="absolute -left-[9999px] top-0 z-50 focus:left-2 focus:top-2 focus:inline-block"
    >
      <span className="inline-block rounded-md bg-primary px-4 py-2 font-semibold text-text-on-primary">
        Skip to content
      </span>
    </a>
  );
}