import type { Checkout } from '../types/trip-details'

interface RazorpayResult {
  razorpay_payment_id: string
  razorpay_signature: string
}

interface RazorpayOptions {
  key: string
  order_id: string
  name: string
  description: string
  theme: { color: string }
  handler: (result: RazorpayResult) => void
  modal: { ondismiss: () => void }
}

declare global {
  interface Window {
    Razorpay?: new (options: RazorpayOptions) => { open: () => void }
  }
}

const SCRIPT = 'https://checkout.razorpay.com/v1/checkout.js'

function loadScript(): Promise<void> {
  if (window.Razorpay) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = SCRIPT
    script.onload = () => resolve()
    script.onerror = () => {
      script.remove()
      reject(new Error('The payment window could not be loaded.'))
    }
    document.head.append(script)
  })
}

/** Opens Razorpay's own window. Returns null if the user closes it without paying. */
export async function payWithRazorpay(
  checkout: Checkout,
): Promise<{ paymentId: string; signature: string } | null> {
  await loadScript()
  const Razorpay = window.Razorpay
  if (!Razorpay) throw new Error('The payment window could not be loaded.')

  return new Promise((resolve) => {
    new Razorpay({
      key: checkout.gatewayKey,
      order_id: checkout.orderId,
      name: 'TripPilot',
      description: 'Trip bookings (test mode)',
      theme: { color: '#07575f' },
      handler: (result) =>
        resolve({
          paymentId: result.razorpay_payment_id,
          signature: result.razorpay_signature,
        }),
      modal: { ondismiss: () => resolve(null) },
    }).open()
  })
}
