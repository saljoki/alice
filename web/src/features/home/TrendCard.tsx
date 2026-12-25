import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import type { CheckinDays } from '../../api/types.ts'
import { longDay, shortDay } from '../../domain/dates.ts'
import { runsOf } from '../../domain/trend.ts'
import { queries } from '../../queries/queries.ts'
import { Card, Loaded } from '../../ui/index.ts'
import './trend.css'

type Day = CheckinDays['days'][number]
type PlotProps = { name: string; days: Day[]; values: (number | null)[]; active: number | null; onActive: (index: number | null) => void }

const middle = (index: number) => index + 0.5

/** One feeling per picture, because for stress low is good and for mood high is. */
function Plot({ name, days, values, active, onActive }: PlotProps) {
  return (
    <div className="trend-plot">
      <h3 className="trend-name">{name}</h3>
      <div className="trend-scale" aria-hidden="true">
        <span>10</span>
        <span>0</span>
      </div>
      <div className="trend-area" aria-hidden="true" onPointerLeave={({ pointerType }) => pointerType === 'mouse' && onActive(null)}>
        <svg viewBox={`0 0 ${days.length} 10`} preserveAspectRatio="none">
          {runsOf(values).map((run) => (
            <polyline key={run[0]!.index} points={run.map(({ index, value }) => `${middle(index)},${10 - value}`).join(' ')} />
          ))}
        </svg>
        {values.map((value, index) => (
          <i
            key={days[index]!.date}
            className={`trend-day${index === active ? ' trend-day-active' : ''}`}
            onPointerEnter={() => onActive(index)}
            onPointerDown={() => onActive(index)}
          >
            {value === null ? null : <b style={{ bottom: `${value * 10}%` }} />}
          </i>
        ))}
      </div>
    </div>
  )
}

const inWords = ({ date, checkin }: Day) =>
  `${longDay(date)}: ${checkin ? `stress ${checkin.stress}, mood ${checkin.mood}` : 'no check-in'}`

function Trend({ days }: { days: Day[] }) {
  const [active, setActive] = useState<number | null>(null)
  if (days.every((day) => day.checkin === null)) return <p>Your check-ins show up here, from the first one on.</p>
  const shown = active === null ? undefined : days[active]
  const shared = { days, active, onActive: setActive }
  return (
    <>
      <p className="small soft trend-reading">{shown ? inWords(shown) : 'From 0 to 10. Days without a check-in are left blank.'}</p>
      <div className="trend-plots">
        <Plot name="Stress" values={days.map((day) => day.checkin?.stress ?? null)} {...shared} />
        <Plot name="Mood" values={days.map((day) => day.checkin?.mood ?? null)} {...shared} />
        <p className="trend-dates small soft" aria-hidden="true">
          <span>{shortDay(days[0]!.date)}</span>
          <span>Today</span>
        </p>
      </div>
      <details className="trend-table">
        <summary>See this as a table</summary>
        <table>
          <thead>
            <tr>
              <th scope="col">Day</th>
              <th scope="col">Stress</th>
              <th scope="col">Mood</th>
            </tr>
          </thead>
          <tbody>
            {days.toReversed().map(({ date, checkin }) => (
              <tr key={date}>
                <th scope="row">{longDay(date)}</th>
                {checkin ? (
                  <>
                    <td>{checkin.stress}</td>
                    <td>{checkin.mood}</td>
                  </>
                ) : (
                  <td colSpan={2} className="soft">
                    No check-in
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </>
  )
}

/** The user's own entries of the last 14 days (D-58), and nothing worked out from them. */
export function TrendCard() {
  const checkins = useQuery(queries.checkins())
  return (
    <Card labelledBy="trend">
      <h2 id="trend">Your last 14 days</h2>
      <Loaded query={checkins}>{({ days }) => <Trend days={days} />}</Loaded>
    </Card>
  )
}
