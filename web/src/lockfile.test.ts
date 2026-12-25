import { expect, it } from 'vitest'
import lock from '../package-lock.json' with { type: 'json' }

type Package = { integrity?: string; resolved?: string }

/** npm leaves both out when it writes the file from an existing node_modules. `npm ci` then installs whatever it is given. */
it('has the checksum and the source of every library, so that npm ci refuses a changed one', () => {
  const { '': _self, ...packages } = lock.packages as Record<string, Package>
  const unchecked = Object.entries(packages).filter(([, { integrity, resolved }]) => !integrity?.startsWith('sha512-') || !resolved?.startsWith('https://registry.npmjs.org/'))
  expect(unchecked.map(([path]) => path)).toEqual([])
})
