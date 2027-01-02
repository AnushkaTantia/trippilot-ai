import { emailed, expect, PASSWORD, savedTrip, signedIn, test } from './support.ts'

test('signs out, and back in to the page that was wanted', async ({ page }) => {
  const { email, token } = await signedIn(page)
  const trip = await savedTrip(page, token)
  await page.goto('/dashboard')
  await page.getByRole('button', { name: /account|menu/i }).first().click()
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page.getByRole('link', { name: 'Sign in' }).first()).toBeVisible()

  await page.goto(`/trips/${trip}`)
  await page.getByLabel('Email address').fill(email)
  await page.getByLabel('Password', { exact: true }).fill('not-the-password')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page).toHaveURL(new RegExp(`/trips/${trip}$`))
  await expect(page.getByRole('heading', { level: 1, name: /to Jaipur/ })).toBeVisible()
})

test('chooses a new password with the link from the email', async ({ page }) => {
  const { email } = await signedIn(page)
  await page.context().clearCookies()
  await page.goto('/forgot-password')
  await page.getByLabel('Email address').fill(email)
  await page.getByRole('button', { name: 'Send me a link' }).click()
  await expect(page.getByRole('button', { name: 'Send it again' })).toBeVisible()
  await page.goto(await emailed(email, 'link'))
  await page.getByLabel('Password', { exact: true }).fill(`${PASSWORD}-new`)
  await page.getByLabel('Password again').fill(`${PASSWORD}-new`)
  await page.getByRole('button', { name: /password/i }).last().click()
  await expect(page).toHaveURL(/dashboard/)
})
