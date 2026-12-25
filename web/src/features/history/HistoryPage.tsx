import { useInfiniteQuery } from '@tanstack/react-query'
import type { InfiniteData, UseQueryResult } from '@tanstack/react-query'
import { Page } from '../../app/Page.tsx'
import type { History } from '../../api/types.ts'
import { longDay } from '../../domain/dates.ts'
import { minutesText } from '../../domain/guide.ts'
import { pillarNames } from '../../domain/pillars.ts'
import { queries } from '../../queries/queries.ts'
import { Button, Card, Loaded, PillarIcon, problemText, Status } from '../../ui/index.ts'
import { TrendCard } from '../home/TrendCard.tsx'
import './history.css'

const Activity = ({ item }: { item: History['items'][number] }) => (
  <li className="past">
    <PillarIcon pillar={item.pillars[0] ?? 'calm'} size={40} label={item.pillars.map((pillar) => pillarNames[pillar]).join(' and ')} />
    <div>
      <h3 className="past-name">{item.activityName}</h3>
      <p className="small soft">
        {longDay(item.completedOn)}, {minutesText(item.minutes)}
      </p>
    </div>
    {item.rating === null ? null : (
      <span className="small soft">Rated {item.rating} of 5</span>
    )}
  </li>
)

export function HistoryPage() {
  const history = useInfiniteQuery(queries.history())
  return (
    <Page title="History">
      <div className="history">
        <Card labelledBy="past">
          <h2 id="past">What you’ve done</h2>
          <Loaded query={history as UseQueryResult<InfiniteData<History>>}>
            {({ pages }) => {
              const items = pages.flatMap((page) => page.items)
              if (items.length === 0) return <p>Activities you finish show up here.</p>
              return (
                <ul className="past-list">
                  {items.map((item) => (
                    <Activity key={item.id} item={item} />
                  ))}
                </ul>
              )
            }}
          </Loaded>
          {history.isFetchNextPageError ? (
            <Status tone="error">
              <p>{problemText(history.error)}</p>
            </Status>
          ) : null}
          {history.hasNextPage ? (
            <div>
              <Button variant="secondary" busy={history.isFetchingNextPage} onClick={() => void history.fetchNextPage()}>
                Show earlier ones
              </Button>
            </div>
          ) : null}
        </Card>
        <TrendCard />
      </div>
    </Page>
  )
}
