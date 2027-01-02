import AxeBuilder from '@axe-core/playwright'
import type { Page } from '@playwright/test'

import { ADMIN } from './places.ts'
import { call, expect, inDays, PASSWORD, savedTrip, signedIn, signedInAsAdmin, test } from './support.ts'

const ADMIN_ACTION = { admin: ADMIN, createdAt: '2027-01-02T10:00:00' }
const PAYMENT = {
  payment: {
    id: 1,
    tripTitle: 'Delhi to Jaipur, 4 days',
    person: 'asha.with.a.very.long.address@example.com',
    total: 18250,
    refunded: 500,
    status: 'CONFIRMED',
    createdAt: '2027-01-02T09:00:00',
  },
  details: {
    personId: 1,
    gateway: 'demo',
    orderId: 'demo_order_0123456789abcdef0123456789abcdef',
    paymentId: 'demo_pay_1',
    refundId: null,
    goodwill: 500,
    failureReason: null,
    attempts: 0,
    nextRunAt: null,
  },
  canPayBack: 17750,
  canCancel: true,
  bookings: [
    {
      id: 1,
      type: 'TRAIN',
      title: 'Train from Delhi to Jaipur',
      price: 1800,
      startsAt: '2027-02-10T06:00:00',
      status: 'BOOKED',
      reference: 'PNR123',
      charge: null,
    },
  ],
  history: [{ ...ADMIN_ACTION, action: 'PAID_BACK', amount: 500, reason: 'The cab was late' }],
}

const OPEN_PAGES = [
  '/',
  '/plan',
  '/destinations',
  '/login',
  '/register',
  '/forgot-password',
  '/help',
  '/contact',
  '/privacy',
  '/terms',
  '/cancellations',
  '/credits',
  '/no-such-page',
]
const MY_PAGES = ['/dashboard', '/trips', '/trips/new', '/account', '/devices', '/preferences', '/travellers']
const TRIP_PAGES = ['', '?tab=booking', '?tab=tickets', '?tab=group', '?tab=costs', '?tab=details', '/edit', '/sheet']

const ADMIN_PAGES = ['/admin', '/admin/find', '/admin/messages', '/admin/problems', '/admin/people/', '/admin/payments/1']

/** The admin area with a person in it, and with a payment that only the demo booking could make. */
async function adminPages(page: Page): Promise<string[]> {
  const { token } = await signedInAsAdmin(page)
  const { people } = await call<{ people: { id: number }[] }>(page, 'POST', 'admin/search', { text: ADMIN }, token)
  await page.route('**/api/v1/admin/payments/1', (route) => route.fulfill({ json: PAYMENT }))
  return ADMIN_PAGES.map((path) => (path.endsWith('/people/') ? path + people[0].id : path))
}

async function opened(page: Page, path: string) {
  await page.goto(path)
  await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1)
  await expect(page.getByText('Loading', { exact: true })).toHaveCount(0)
}

/** The rules of WCAG 2.2, levels A and AA, as far as a program can check them. */
async function check(page: Page, where: string) {
  const { violations: all } = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice'])
    .analyze()
  // Pins on the map may overlap: the same sights are in the list next to it, which WCAG 2.5.8 allows.
  const violations = all
    .map((rule) => ({
      ...rule,
      nodes: rule.nodes.filter(({ html }) => rule.id !== 'target-size' || !html.includes('leaflet-marker-icon')),
    }))
    .filter(({ nodes }) => nodes.length > 0)
  const found = violations.map(({ id, nodes }) => `${id}: ${nodes.map(({ html }) => html.slice(0, 160)).join(' | ')}`)
  expect.soft(found, where).toEqual([])
}

/** What sticks out of the page to the right, so that people would have to scroll sideways. */
function sticksOut(page: Page) {
  return page.evaluate(() => {
    // Not window.innerWidth: phones zoom out until everything fits, and then it is as wide as the page.
    const width = document.documentElement.clientWidth
    if (document.documentElement.scrollWidth <= width) return []
    const isOut = (element: Element | null) =>
      element !== null && element.getBoundingClientRect().right > width + 1
    const isCut = (element: Element | null): boolean =>
      element !== null && (getComputedStyle(element).overflowX !== 'visible' || isCut(element.parentElement))
    const culprits = [...document.querySelectorAll('main *, header *, nav *, footer *')].filter(
      (element) => isOut(element) && !isOut(element.parentElement) && !isCut(element.parentElement),
    )
    return ['the page', ...culprits.slice(0, 8).map((element) => element.outerHTML.slice(0, 200))]
  })
}

test.describe('everybody can use', () => {
  test.slow()

  test('the open pages', async ({ page }) => {
    for (const path of OPEN_PAGES) {
      await opened(page, path)
      await check(page, path)
    }
  })

  test('the pages of an account', async ({ page }) => {
    await signedIn(page)
    for (const path of MY_PAGES) {
      await opened(page, path)
      await check(page, path)
    }
  })

  test('a trip', async ({ page }) => {
    const { token } = await signedIn(page)
    const trip = await savedTrip(page, token)
    for (const path of TRIP_PAGES) {
      await opened(page, `/trips/${trip}${path}`)
      await check(page, path)
    }
  })

  test('a plan, and the windows to change it', async ({ page }) => {
    await page.goto(`/plan?from=Delhi&to=Jaipur`)
    await page.getByLabel('Where do you start?').fill('Delhi')
    await page.getByLabel('Where do you want to go?').fill('Jaipur')
    await page.getByLabel('When do you leave?').fill(inDays(40))
    await page.getByLabel('When do you come back?').fill(inDays(43))
    await page.getByRole('button', { name: 'Plan my trip' }).click()
    await expect(page.getByRole('heading', { name: /to Jaipur, 4 days/ })).toBeVisible({ timeout: 40_000 })
    await check(page, 'plan')
    await page.getByRole('tab', { name: /Day 1/ }).click()
    await check(page, 'day 1')
    await page.getByRole('button', { name: /^Compare/ }).first().click()
    await expect(page.getByRole('dialog')).toBeVisible()
    await check(page, 'compare')
  })

  test('the admin area', async ({ page }) => {
    for (const path of await adminPages(page)) {
      await opened(page, path)
      for (const closed of await page.locator('main details').all()) await closed.evaluate((it) => it.setAttribute('open', ''))
      await check(page, path)
    }
    await page.getByRole('button', { name: 'Give money back' }).click()
    await check(page, 'form to give money back')
  })
})

test.describe('big letters and narrow screens hide nothing', () => {
  test.slow()

  async function measure(page: Page, paths: string[]) {
    for (const path of paths) {
      await page.setViewportSize({ width: 320, height: 700 })
      await opened(page, path)
      expect.soft(await sticksOut(page), `${path} at 320 points`).toEqual([])
      // Somebody who has set double letters in the browser
      await page.setViewportSize({ width: 412, height: 800 })
      await page.addStyleTag({ content: 'html { font-size: 200% }' })
      expect.soft(await sticksOut(page), `${path} with double letters`).toEqual([])
    }
  }

  test('on the open pages', ({ page }) => measure(page, OPEN_PAGES))

  test('on the pages of an account', async ({ page }) => {
    await signedIn(page)
    await measure(page, MY_PAGES)
  })

  test('in the admin area', async ({ page }) => {
    await measure(page, await adminPages(page))
  })

  test('on a trip', async ({ page }) => {
    const { token } = await signedIn(page)
    const trip = await savedTrip(page, token)
    await measure(page, TRIP_PAGES.map((part) => `/trips/${trip}${part}`))
  })
})

test('works with the keyboard alone', async ({ page }) => {
  const { email } = await signedIn(page)
  await page.context().clearCookies()
  await page.goto('/login')
  await page.keyboard.press('Tab')
  await expect(page.getByRole('link', { name: 'Skip to the content' })).toBeFocused()
  await page.keyboard.press('Enter')
  await page.keyboard.press('Tab')
  await expect(page.getByLabel('Email address')).toBeFocused()
  await page.keyboard.type(email)
  await page.keyboard.press('Tab')
  await page.keyboard.type(PASSWORD)
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(/dashboard/)

  await page.goto('/plan')
  await page.getByLabel('Where do you want to go?').focus()
  await page.keyboard.type('Jaip')
  await expect(page.getByRole('option').first()).toBeVisible()
  await expect(page.getByRole('status').filter({ hasText: /town/ }), 'screen readers hear about the list').toHaveCount(1)
  await page.keyboard.press('ArrowDown')
  await page.keyboard.press('Enter')
  await expect(page.getByLabel('Where do you want to go?')).toHaveValue(/Jaipur/)
})

test('screen readers hear that there is a new page', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('contentinfo').getByRole('link', { name: 'Help centre' }).click()
  await expect(page).toHaveTitle(/^How can we help/)
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused()
})
