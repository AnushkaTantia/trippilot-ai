import { emailed, expect, inDays, newEmail, PASSWORD, signedIn, test } from './support.ts'

const TICKET = {
  name: 'Train ticket.pdf',
  mimeType: 'application/pdf',
  buffer: Buffer.from('%PDF-1.4\n% a ticket for the test\n%%EOF'),
}

test('a visitor plans a trip, saves it, books and travels with a friend', async ({ page, browser }) => {
  await test.step('plan from the home page, without an account', async () => {
    await page.goto('/')
    const search = page.getByRole('form', { name: 'Plan a trip' })
    await search.getByLabel('From').fill('Delhi')
    await search.getByLabel('To', { exact: true }).fill('Jaip')
    await search.getByRole('option', { name: /Jaipur/ }).click()
    await search.getByLabel('Leave on').fill(inDays(40))
    await search.getByLabel('Come back on').fill(inDays(43))
    await search.getByRole('button', { name: 'Plan my trip' }).click()
    await expect(page.getByRole('heading', { name: /to Jaipur, 4 days/ })).toBeFocused({ timeout: 40_000 })
    await expect(page.getByText('Taxes are included: about')).toBeVisible()
  })

  await test.step('change the plan', async () => {
    await page.getByRole('button', { name: 'Change this plan' }).click()
    await page.getByRole('button', { name: 'Temples' }).click()
    await page.getByText('More choices').click()
    await page.getByLabel('Travel by').selectOption('TRAIN')
    await page.getByRole('button', { name: 'Plan my trip' }).click()
    await expect(page.getByRole('heading', { name: /to Jaipur, 4 days/ })).toBeFocused({ timeout: 40_000 })
  })

  await test.step('save it with a new account', async () => {
    await page.getByRole('link', { name: 'Save this trip' }).first().click()
    if (page.url().endsWith('/login')) await page.getByRole('link', { name: 'Create an account' }).click()
    const email = newEmail()
    await page.getByLabel('First name').fill('Meera')
    await page.getByLabel('Email address').fill(email)
    await page.getByLabel('Password', { exact: true }).fill(PASSWORD)
    await page.getByLabel('Password again').fill(PASSWORD)
    await page.getByLabel(/I am 18 or older/).check()
    await page.getByLabel(/TripPilot may use my data/).check()
    await page.getByRole('button', { name: 'Create account' }).click()
    await page.getByLabel('Code from the email').fill(await emailed(email, 'code'))
    await page.getByRole('button', { name: 'Finish' }).click()
    await expect(page.getByText('Your trip is saved.')).toBeVisible({ timeout: 30_000 })
  })

  const context = await browser.newContext()
  const friend = await context.newPage()

  await test.step('invite a friend', async () => {
    await page.getByRole('tab', { name: 'Group' }).click()
    await page.getByRole('button', { name: 'Create link' }).click()
    const invitation = await page.getByLabel('Invitation link').inputValue()
    await signedIn(friend, 'Ravi')
    await friend.goto(invitation)
    await friend.getByRole('button', { name: 'Join the trip' }).click()
    await expect(friend.getByRole('heading', { level: 1, name: /to Jaipur/ })).toBeVisible()
  })

  await test.step('tick off the train, with what it cost', async () => {
    await page.getByRole('tab', { name: 'Booking' }).click()
    await expect(page.getByText('0 of 3 booked')).toBeVisible()
    await page.getByRole('button', { name: 'I have booked this' }).first().click()
    await page.getByLabel('PNR number').fill('4512345678')
    await page.getByLabel('What you paid').fill('1800')
    await page.getByRole('button', { name: 'Save', exact: true }).click()
    await expect(page.getByText('1 of 3 booked')).toBeVisible()
  })

  await test.step('keep the ticket and print the sheet', async () => {
    await page.getByRole('tab', { name: 'Tickets' }).click()
    await page.getByLabel('Add the ticket').setInputFiles(TICKET)
    await expect(page.getByRole('button', { name: /^Train ticket\.pdf/ })).toBeVisible()
    const download = page.waitForEvent('download')
    await page.getByRole('button', { name: 'Save Train ticket.pdf on this device' }).click()
    expect((await download).suggestedFilename()).toBe('Train ticket.pdf')
    await page.getByRole('link', { name: 'Print the trip sheet' }).click()
    await expect(page.getByText('4512345678')).toBeVisible()
    await page.getByRole('link', { name: 'Back to the tickets' }).click()
  })

  await test.step('a second friend joins later, and the owner shares the train with them', async () => {
    await page.getByRole('tab', { name: 'Group' }).click()
    await page.getByRole('button', { name: 'Create link' }).click()
    const invitation = await page.getByLabel('Invitation link').inputValue()
    const later = await browser.newContext()
    const second = await later.newPage()
    await signedIn(second, 'Zoya')
    await second.goto(invitation)
    await second.getByRole('button', { name: 'Join the trip' }).click()
    await expect(second.getByRole('heading', { level: 1, name: /to Jaipur/ })).toBeVisible()
    await second.getByRole('tab', { name: 'Costs' }).click()
    await expect(second.getByText('Ravi pays Meera ₹900')).toBeVisible()
    await expect(second.getByText(/^Share the earlier costs/)).toHaveCount(0)
    await later.close()

    await page.getByRole('tab', { name: 'Costs' }).click()
    await expect(page.getByRole('heading', { name: 'Share the earlier costs with Zoya too?' })).toBeVisible()
    await expect(page.getByText('Zoya pays ₹600 of these in all')).toBeVisible()
    await page.getByRole('button', { name: 'Yes, share these' }).click()
    await expect(page.getByText('Zoya pays Meera ₹600')).toBeVisible()
    await expect(page.getByText('Ravi pays Meera ₹600')).toBeVisible()

    await page.getByRole('button', { name: 'Change what Zoya shares' }).click()
    await page.getByRole('checkbox', { name: /train/ }).uncheck()
    await page.getByRole('button', { name: 'Save', exact: true }).click()
    await expect(page.getByText('Zoya joined later and shares none of the earlier costs.')).toBeVisible()
  })

  await test.step('the friend sees the ticket and shares the cost', async () => {
    await friend.getByRole('tab', { name: 'Tickets' }).click()
    await expect(friend.getByRole('button', { name: /^Train ticket\.pdf/ })).toBeVisible()
    await friend.getByRole('tab', { name: 'Costs' }).click()
    await expect(friend.getByText('Ravi pays Meera ₹900')).toBeVisible()
    await context.close()
  })

  await test.step('cancel the train and keep only what was lost', async () => {
    await page.getByRole('tab', { name: 'Booking' }).click()
    await page.getByText('Do you have to cancel?').click()
    await page.getByRole('button', { name: 'I have cancelled it there' }).click()
    await page.getByLabel(/do you get back/).fill('1500')
    await page.getByRole('button', { name: 'Take it off the list' }).click()
    await expect(page.getByText('0 of 3 booked')).toBeVisible()
    await page.getByRole('tab', { name: 'Costs' }).click()
    await expect(page.getByText(/^Cancelled: /)).toBeVisible()
    await expect(page.getByText('₹300').first()).toBeVisible()
  })
})
