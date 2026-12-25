import { readFileSync } from 'node:fs'
import { expect, it } from 'vitest'
import { parse } from 'yaml'
import { sosFallback } from './sosFallback.ts'

type Activity = { id: string; name: string; description: string; rhythmFrom?: string; rhythm?: unknown; versions: { minutes: number }[] }

const config = (name: string) => parse(readFileSync(`../config/${name}`, 'utf8'))

it('offers the same exercises offline as the backend does', () => {
  const activities: Activity[] = config('catalogue/flexible-plan.yaml').activities
  const sos: Activity[] = config('catalogue/sos.yaml').activities
  expect(sosFallback.exercises).toEqual(
    sos.map(({ id, name, description, rhythmFrom, versions }) => ({
      id,
      name,
      description,
      rhythm: activities.find((one) => one.id === rhythmFrom)?.rhythm,
      minutes: versions[0]?.minutes,
    })),
  )
  expect(sosFallback.suggested).toBe(config('plan.yaml').sos.cyclic_sighing)
})
