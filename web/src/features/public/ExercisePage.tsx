import { Part, PublicPage } from './PublicPage.tsx'

export function ExercisePage() {
  return (
    <PublicPage title="Exercise and your health" intro="Moving a little more is good for most people. A few things to know before you start." draft="exercise">
      <Part title="Talk to your GP first if">
        <ul className="plain-list">
          <li>you have a heart or lung condition, or any illness that you’re being treated for</li>
          <li>you’ve had chest pain, dizziness or fainting, at rest or when you move</li>
          <li>you’re pregnant or have recently had a baby</li>
          <li>you’ve had an injury or an operation not long ago</li>
          <li>you haven’t been active for a long time and aren’t sure what’s right for you.</li>
        </ul>
      </Part>
      <Part title="While you’re moving">
        <ul className="plain-list">
          <li>Go at a pace that lets you talk. Slower is fine, and so is a break.</li>
          <li>Stop if something hurts, or if you feel dizzy, sick or unusually short of breath.</li>
          <li>Wear shoes you can walk in, drink enough, and look out for traffic and slippery ground.</li>
        </ul>
        <p>
          <strong>Call 999 if you have chest pain that doesn’t go away, or trouble breathing.</strong>
        </p>
      </Part>
      <Part title="Breathing and quiet exercises">
        <p>Breathe as softly as feels good. If you feel light-headed, go back to your normal breathing. You can keep your eyes open in every exercise and stop at any point.</p>
        <p>Never do a breathing exercise or a meditation while you’re driving, in water, or anywhere you need to pay attention.</p>
      </Part>
      <Part title="What Alice can’t know">
        <p>Alice’s activities are general suggestions. They aren’t made for a particular illness or injury, and they don’t replace advice from someone who knows your health.</p>
      </Part>
    </PublicPage>
  )
}
