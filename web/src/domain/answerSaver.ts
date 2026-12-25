import type { Answers } from '../api/types.ts'

export type SaveState = 'saved' | 'failed'

/**
 * Saves every answer in the background, one call at a time. Answers given meanwhile go into the next call. After a
 * failure they wait for the next answer: completing the questionnaire sends all of them once more, so none can get lost.
 */
export class AnswerSaver {
  private waiting: Answers = {}
  private running: Promise<void> | null = null
  private stopped = false
  private readonly send: (answers: Answers) => Promise<unknown>
  private readonly onChange: (state: SaveState) => void

  constructor(send: (answers: Answers) => Promise<unknown>, onChange: (state: SaveState) => void) {
    this.send = send
    this.onChange = onChange
  }

  add(itemId: string, value: number): void {
    this.waiting = { ...this.waiting, [itemId]: value }
    this.stopped = false
    this.running ??= this.run()
  }

  /** Before completing: starts no new call, and waits for the one on its way. */
  async stop(): Promise<void> {
    this.stopped = true
    await this.running
  }

  private async run(): Promise<void> {
    while (!this.stopped && Object.keys(this.waiting).length > 0) {
      const batch = this.waiting
      this.waiting = {}
      try {
        await this.send(batch)
        this.onChange('saved')
      } catch {
        this.waiting = { ...batch, ...this.waiting }
        this.onChange('failed')
        break
      }
    }
    this.running = null
  }
}
