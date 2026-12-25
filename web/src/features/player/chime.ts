let context: AudioContext | null = null

/** Browsers only allow sound after a press, so call this from the button that starts the activity. */
export function prepareChime(): void {
  try {
    context ??= new AudioContext()
    // Without a sound output, this fails when the user leaves the page. The chime is only an extra.
    context.resume().catch(() => undefined)
  } catch {
    context = null
  }
}

/** One soft tone that fades out, for people who follow an activity with their eyes closed. */
export function chime(): void {
  if (!context) return
  const start = context.currentTime
  const volume = context.createGain()
  volume.gain.setValueAtTime(0, start)
  volume.gain.linearRampToValueAtTime(0.12, start + 0.04)
  volume.gain.exponentialRampToValueAtTime(0.0001, start + 1.8)
  volume.connect(context.destination)
  const tone = context.createOscillator()
  tone.frequency.value = 392
  tone.connect(volume)
  tone.start(start)
  tone.stop(start + 1.9)
}
