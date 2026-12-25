/**
 * For a change that replaces most of a screen without leaving it, where the button that was pressed is gone afterwards.
 * Without this, the keyboard and a screen reader would start again at the top of the page.
 */
export const focusHeading = (): void => {
  setTimeout(() => document.querySelector<HTMLElement>('main h1')?.focus({ preventScroll: true }))
}
