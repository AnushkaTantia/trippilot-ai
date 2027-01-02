import { call, expect, newEmail, PASSWORD, signedIn, signedInAsAdmin, test } from './support.ts'

test('the team helps a person, and the person is told', async ({ page, browser }) => {
  const context = await browser.newContext()
  const person = await context.newPage()
  const { email } = await signedIn(person, 'Kabir')
  await signedInAsAdmin(page)

  await test.step('nobody else finds the admin area', async () => {
    await person.goto('/admin')
    await expect(person.getByRole('heading', { name: 'This page does not exist' })).toBeVisible()
    await person.getByRole('button', { name: 'Your account' }).click()
    await expect(person.getByRole('link', { name: 'My account' })).toBeVisible()
    await expect(person.getByRole('link', { name: 'Admin area' })).toHaveCount(0)
  })

  await test.step('answer a message', async () => {
    const { reference } = await call<{ reference: string }>(person, 'POST', 'support/messages', {
      topic: 'COMPLAINT',
      name: 'Kabir',
      email,
      message: 'The hotel was closed.',
    })
    await page.goto('/')
    await page.getByRole('button', { name: 'Your account' }).click()
    await page.getByRole('link', { name: 'Admin area' }).click()
    await expect(page.getByRole('heading', { name: 'How TripPilot is doing' })).toBeVisible()
    await page.getByRole('navigation', { name: 'Admin area' }).getByRole('link', { name: 'Messages' }).click()
    const message = page.getByRole('article').filter({ hasText: reference })
    await message.getByLabel('Your answer, sent by email').fill('We are sorry.')
    await message.getByRole('button', { name: 'Send the answer' }).click()
    await expect(page.getByText('Your answer to Kabir is on its way.')).toBeVisible()
    await expect(message.getByText('Our answer')).toBeVisible()
  })

  await test.step('find and block the account', async () => {
    await page.getByRole('navigation', { name: 'Admin area' }).getByRole('link', { name: 'Find' }).click()
    await page.getByLabel(/^Name, email address/).fill(email)
    await page.getByRole('button', { name: 'Find', exact: true }).click()
    await page.getByRole('link', { name: new RegExp(email) }).click()
    await page.getByRole('button', { name: 'Block this account' }).click()
    await page.getByLabel(/^Why\?/).fill('Sends advertising')
    await page.getByLabel('Your own password').fill('Not-My-Password-1')
    await page.getByRole('button', { name: 'Block this account' }).click()
    await expect(page.getByRole('alert')).toBeVisible()
    await page.getByLabel('Your own password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Block this account' }).click()
    await expect(page.getByText('The account is blocked.')).toBeVisible()
    await expect(page.getByText('Sends advertising')).toBeVisible()
  })

  await test.step('the person is signed out and learns why they cannot sign in', async () => {
    await person.goto('/trips')
    await expect(person).toHaveURL(/login/)
    await person.getByLabel('Email address').fill(email)
    await person.getByLabel('Password', { exact: true }).fill(PASSWORD)
    await person.getByRole('button', { name: 'Sign in', exact: true }).click()
    await expect(person.getByRole('alert')).toContainText('blocked')
    await context.close()
  })

  await test.step('open it again', async () => {
    await page.getByRole('button', { name: 'Open the account again' }).click()
    await page.getByLabel(/^Why\?/).fill('It was a mistake')
    await page.getByLabel('Your own password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Open the account again' }).click()
    await expect(page.getByText('The account is open again.')).toBeVisible()
  })
})

test('a mistake in a browser reaches the list of problems', async ({ page, browser }) => {
  // A page of its own, because all others fail the test when they have a mistake.
  const context = await browser.newContext()
  const visitor = await context.newPage()
  const name = `Mistake ${newEmail().replace(/[^a-z]/g, '')}`
  await visitor.goto('/help')
  await visitor.evaluate((message) => {
    setTimeout(() => {
      throw new TypeError(message)
    })
  }, name)

  await signedInAsAdmin(page)
  await expect(async () => {
    await page.goto('/admin/problems')
    await expect(page.getByText(name).first()).toBeVisible({ timeout: 1_000 })
  }).toPass({ timeout: 20_000 })
  await context.close()
  const mistake = page.getByRole('listitem').filter({ hasText: name })
  await expect(mistake).toContainText('In a browser, on /help')
  await mistake.getByRole('button', { name: /^Repaired/ }).click()
  await expect(mistake.getByRole('button', { name: /^Repaired/ })).toHaveCount(0)
})
