/** Saves text as a file on this device. */
export const saveFile = (name: string, type: string, text: string) =>
  saveBlob(name, new Blob([text], { type: `${type};charset=utf-8` }))

export function saveBlob(name: string, content: Blob) {
  const url = URL.createObjectURL(content)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  link.click()
  // Some browsers read the file a moment later.
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}

const escape = (text: string) =>
  text.replace(/[&<>"]/g, (sign) => `&#${sign.charCodeAt(0)};`)

/** "costsYouPaid" becomes "Costs you paid". */
function inWords(name: string): string {
  const words = name.replace(/([A-Z])/g, ' $1').toLowerCase()
  return words.charAt(0).toUpperCase() + words.slice(1)
}

const isRow = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value)

function show(value: unknown): string {
  if (value === true) return 'Yes'
  if (value === false) return 'No'
  if (Array.isArray(value)) return value.some(isRow) ? rows(value) : escape(value.join(', '))
  if (isRow(value)) return rows([value])
  // Nobody plans by the second.
  return escape(String(value).replace(/\b(\d\d:\d\d):\d\d$/, '$1'))
}

/** A table when the rows are simple, otherwise one block for each. */
function rows(values: unknown[]): string {
  const list = values.filter(isRow)
  const names = [...new Set(list.flatMap(Object.keys))]
  const isSimple = list.length > 1 && list.every((row) => !Object.values(row).some(Array.isArray))
  if (isSimple) {
    const line = (row: Record<string, unknown>) =>
      `<tr>${names.map((name) => `<td>${row[name] === undefined ? '' : show(row[name])}</td>`).join('')}</tr>`
    return `<div class="wide"><table><tr>${names.map((name) => `<th>${inWords(name)}</th>`).join('')}</tr>${list.map(line).join('')}</table></div>`
  }
  return list
    .map(
      (row) =>
        `<dl>${Object.entries(row)
          .map(([name, value]) => `<dt>${inWords(name)}</dt><dd>${show(value)}</dd>`)
          .join('')}</dl>`,
    )
    .join('')
}

/** A page that everybody can open and print, without TripPilot. */
export function readablePage(data: Record<string, unknown>, day: string): string {
  const sections = Object.entries(data).map(([name, value]) => {
    const isEmpty = Array.isArray(value) && value.length === 0
    return `<h2>${inWords(name)}</h2>${isEmpty ? '<p>Nothing here.</p>' : show(value)}`
  })
  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>My TripPilot data</title>
<style>
body { font: 16px/1.5 system-ui, sans-serif; max-width: 60rem; margin: 2rem auto; padding: 0 1rem; color: #0f172a }
h1, h2 { color: #08575c }
h2 { margin-top: 2.5rem; border-bottom: 1px solid #cbd5e1 }
dl { border: 1px solid #cbd5e1; border-radius: .75rem; padding: 1rem }
dt { font-weight: 600 }
dd { margin: 0 0 .75rem; overflow-wrap: anywhere }
.wide { overflow-x: auto }
table { border-collapse: collapse; width: 100% }
th, td { border: 1px solid #cbd5e1; padding: .35rem .6rem; text-align: left; vertical-align: top }
</style>
</head>
<body>
<h1>My TripPilot data</h1>
<p>Everything TripPilot knows about you on ${escape(day)}. Points in time are in UTC, travel times in Indian time.</p>
${sections.join('\n')}
</body>
</html>
`
}
