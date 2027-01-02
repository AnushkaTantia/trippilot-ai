/**
 * With an ordinary website, screen readers start to read when a new page opens. Here only a part of the page is
 * exchanged, so we move to its heading ourselves.
 */
let isExpected = false

export function expectNewPage() {
  isExpected = true
}

/** The heading is there now. Does nothing if the page has put the cursor somewhere already. */
export function newPageIsHere() {
  const main = document.querySelector('main')
  const heading = main?.querySelector('h1')
  if (!isExpected || !main || !heading) return
  isExpected = false
  if (main !== document.activeElement && main.contains(document.activeElement)) return
  heading.tabIndex = -1
  heading.focus({ preventScroll: true })
}
