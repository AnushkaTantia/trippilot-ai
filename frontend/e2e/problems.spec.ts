import { expect, inDays, savedTrip, signedIn, test } from './support.ts'

test('says what is wrong with a town nobody knows', async ({ page }) => {
  await page.goto('/plan')
  await page.getByLabel('Where do you start?').fill('Xyzzqq')
  await page.getByLabel('Where do you want to go?').fill('Jaipur')
  await page.getByLabel('When do you leave?').fill(inDays(40))
  await page.getByLabel('When do you come back?').fill(inDays(42))
  await page.getByRole('button', { name: 'Plan my trip' }).click()
  await expect(page.getByRole('alert')).toContainText('Xyzzqq')
  await expect(page.getByLabel('Where do you want to go?'), 'nothing has to be typed again').toHaveValue('Jaipur')
})

test('goes on after the connection was lost', async ({ page }) => {
  const { token } = await signedIn(page)
  const trip = await savedTrip(page, token)
  const costs = `**/trips/${trip}/expenses`
  await page.route(costs, (route) => route.abort())
  await page.goto(`/trips/${trip}?tab=costs`)
  await expect(page.getByText('We cannot reach TripPilot.')).toBeVisible()
  await page.unroute(costs)
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByText('Spent so far')).toBeVisible()
})

test('a trip of somebody else stays hidden', async ({ page, browser }) => {
  const { token } = await signedIn(page)
  const trip = await savedTrip(page, token)
  const context = await browser.newContext()
  const stranger = await context.newPage()
  await signedIn(stranger)
  for (const path of ['', '/sheet', '/edit']) {
    await stranger.goto(`/trips/${trip}${path}`)
    await expect(stranger.getByRole('heading', { level: 1 })).not.toContainText('Jaipur')
    await expect(stranger.getByText('Rajasthan')).toHaveCount(0)
  }
  await context.close()
})

test('an address that does not exist leads back', async ({ page }) => {
  await page.goto('/no-such-page')
  await expect(page.getByRole('main').getByRole('link').first()).toBeVisible()
})
