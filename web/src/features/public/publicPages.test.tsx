import type { ComponentType } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { expect, test } from 'vitest'
import { AccountDeletionPage } from './AccountDeletionPage.tsx'
import { ExercisePage } from './ExercisePage.tsx'
import { PrivacyNoticePage } from './PrivacyNoticePage.tsx'
import { SupportPage } from './SupportPage.tsx'
import { TermsPage } from './TermsPage.tsx'

const file = '../../../../docs/sign-off/public-pages.md'

const intro = `<!-- Generated from web/src/features/public. Don't edit it here, README.md says how to change it. -->

# The public pages, as users read them

For Legal 5 and 6 and Clinical 11. Everyone can open these pages, also without an account. They are our drafts. What stands in square brackets is missing.`

const pages: ComponentType[] = [PrivacyNoticePage, TermsPage, AccountDeletionPage, ExercisePage, SupportPage]

/** Only what these pages use. The links between them are left out, their names stay. */
function markdown(node: Node): string {
  if (node.nodeType === Node.TEXT_NODE) return node.textContent ?? ''
  if (!(node instanceof Element)) return ''
  const inside = () => [...node.childNodes].map(markdown).join('')
  const line = () => inside().replace(/\s+/g, ' ').trim()
  const items = (mark: (index: number) => string) => `${[...node.children].map((item, index) => `${mark(index)} ${markdown(item).trim()}`).join('\n')}\n\n`
  switch (node.localName) {
    case 'h1':
      return `## ${line()}\n\n`
    case 'h2':
      return `### ${line()}\n\n`
    case 'p':
      return `${line()}\n\n`
    case 'ul':
      return items(() => '-')
    case 'ol':
      return items((index) => `${index + 1}.`)
    case 'li':
      return line()
    case 'dt':
      return `- **${line()}.** `
    case 'dd':
      return `${line()}${node.nextElementSibling ? ' ' : '\n'}`
    case 'dl':
      return `${inside()}\n`
    case 'a':
      return node.classList.contains('button') ? `Button: “${line()}”\n\n` : inside()
    case 'strong':
      return `**${inside()}**`
    case 'nav':
      return ''
    default:
      return inside()
  }
}

function asMarkdown(Page: ComponentType): string {
  const page = document.createElement('div')
  page.innerHTML = renderToStaticMarkup(
    <MemoryRouter>
      <Page />
    </MemoryRouter>,
  )
  return markdown(page).trim()
}

test('docs/sign-off/public-pages.md says what the pages say. If not, run: npm test -- src/features/public -u', async () => {
  await expect(`${[intro, ...pages.map(asMarkdown)].join('\n\n')}\n`).toMatchFileSnapshot(file)
})
