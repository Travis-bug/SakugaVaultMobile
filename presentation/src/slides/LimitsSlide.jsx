import { useState } from 'react'
import { motion } from 'motion/react'
import { FiFileText, FiFilm } from 'react-icons/fi'
import { GO, Eyebrow, FromLeft, Pop, WaveTitle, chainMotion, useChainStep, useSlide } from '../components/kit.jsx'
import { IconBadge } from '../components/Card.jsx'

const LIMITS = [
  {
    icon: FiFilm, head: 'No live streams',
    front: "The back end's scrapers return no stream, so playback uses an openly licensed Blender demo video, credited on screen.",
    back: 'The player, seeking, subtitles and progress are all real; only the video source is a stand-in. The proposal allowed for this.',
  },
  {
    icon: FiFileText, head: 'Placeholder text',
    front: 'Some episode lists and synopses show placeholder text from the same provider outage.',
    back: 'The app shows what the API returns. When the provider is back, the real text appears with no app change.',
  },
]
const TODO = ['Signed release build', 'Deploy the back end', 'Performance checks']

function FlipCard({ item, delay }) {
  const [flipped, setFlipped] = useState(false)
  return (
    <Pop delay={delay} className="flip-wrap">
      <motion.button type="button" className="flip" onClick={() => setFlipped((f) => !f)} aria-pressed={flipped}
        animate={{ rotateY: flipped ? 180 : 0 }} transition={{ duration: 0.8, ease: GO }} whileHover={{ y: -4 }}>
        <span className="face front">
          <span className="side-head"><IconBadge icon={item.icon} /><strong>{item.head}</strong></span>
          <span className="muted">{item.front}</span>
          <span className="flip-hint">Tap for the trade-off ↻</span>
        </span>
        <span className="face back">
          <strong className="accent">The trade-off</strong>
          <span>{item.back}</span>
          <span className="flip-hint">Tap to flip back ↻</span>
        </span>
      </motion.button>
    </Pop>
  )
}

export default function LimitsSlide() {
  const { on } = useSlide()
  const [refs, step] = useChainStep(TODO.length, 'x')
  return (
    <>
      <Eyebrow>Known limitations</Eyebrow>
      <WaveTitle text="What we'd tell you up front" />
      <div className="limits">
        {LIMITS.map((l, i) => <FlipCard key={l.head} item={l} delay={on ? 0.6 + i * 0.22 : 0} />)}
      </div>
      <FromLeft as="h3" className="accent-head" delay={1.2}>Still to do</FromLeft>
      <div className="tags">
        {TODO.map((t, k) => {
          const m = chainMotion({ k, n: TODO.length, step, on, axis: 'x', start: 1.35, stepDur: 0.26 })
          return (
            <motion.span key={t} ref={(el) => (refs.current[k] = el)} className="pill pill-muted" style={{ zIndex: TODO.length - k }} initial={false} {...m}
              whileHover={{ scale: 1.06, borderColor: '#FF8844', color: '#FFC774' }}>
              {t}
            </motion.span>
          )
        })}
      </div>
    </>
  )
}
