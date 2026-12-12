import { useState } from 'react'
import { motion } from 'motion/react'
import { GO, Eyebrow, FromLeft, Phone, WaveTitle, asset, chainMotion, useChainStep, useSlide } from '../components/kit.jsx'

const SHOTS = [
  { src: 'shots/home.webp', alt: 'Home screen' },
  { src: 'shots/search.webp', alt: 'Search screen' },
  { src: 'shots/playing.webp', alt: 'Title page playing an episode' },
]
// Where the front, middle and back phone sit.
const SLOTS = [
  { x: '0%', y: 0, scale: 1, rotate: -3, zIndex: 3, filter: 'brightness(1)' },
  { x: '46%', y: 26, scale: 0.88, rotate: 4, zIndex: 2, filter: 'brightness(0.72)' },
  { x: '86%', y: 52, scale: 0.76, rotate: 9, zIndex: 1, filter: 'brightness(0.5)' },
]
const TAGS = ['Java', 'Room', 'Media3', 'WorkManager']

function PhoneStack() {
  const { on } = useSlide()
  const [order, setOrder] = useState([0, 1, 2]) // order[0] is in front
  const bringFront = (i) => setOrder((o) => (o[0] === i ? [...o.slice(1), i] : [i, ...o.filter((j) => j !== i)]))
  return (
    <div className="stack" aria-label="App screenshots. Tap one to bring it to the front.">
      {SHOTS.map((s, i) => {
        const slot = SLOTS[order.indexOf(i)]
        const front = order[0] === i
        return (
          <motion.div
            key={s.src}
            className="stack-item"
            initial={false}
            animate={on
              ? { ...slot, opacity: 1, y: [null, slot.y - (front ? 46 : 0), slot.y] }
              : { ...SLOTS[2], x: '0%', scale: 0.004, opacity: 0 }}
            transition={on
              ? {
                  default: { duration: 0.85, ease: GO },
                  y: { duration: 0.85, times: [0, 0.4, 1], ease: GO },
                  // swap the stacking order part-way, so the phone slides over the others
                  zIndex: { duration: 0.85, ease: (t) => (t < 0.38 ? 0 : 1) },
                  scale: { type: 'spring', stiffness: 120, damping: 16, delay: 0 },
                  opacity: { duration: 0.4, delay: 0.25 + i * 0.12 },
                }
              : { duration: 0.2 }}
          >
            <Phone src={asset(s.src)} alt={`${s.alt}. ${front ? 'Tap to send it to the back' : 'Tap to bring it to the front'}`} onClick={() => bringFront(i)} />
          </motion.div>
        )
      })}
      <motion.p className="hint" initial={false} animate={{ opacity: on ? 1 : 0 }} transition={{ delay: on ? 1.6 : 0 }}>Tap a screen</motion.p>
    </div>
  )
}

function Tags() {
  const { on } = useSlide()
  const [refs, step] = useChainStep(TAGS.length, 'x')
  return (
    <div className="tags">
      {TAGS.map((t, k) => {
        const m = chainMotion({ k, n: TAGS.length, step, on, axis: 'x', start: 0.9, stepDur: 0.22 })
        return (
          <motion.span key={t} ref={(el) => (refs.current[k] = el)} className="pill" style={{ zIndex: TAGS.length - k }} initial={false} {...m}
            whileHover={{ scale: 1.08, backgroundColor: '#FF8844', color: '#0B0F15' }}>
            {t}
          </motion.span>
        )
      })}
    </div>
  )
}

export default function TitleSlide() {
  return (
    <div className="grid-title">
      <div>
        <Eyebrow>Sakuga Vault</Eyebrow>
        <WaveTitle as="h1" className="display" text="SakugaVault Mobile" />
        <FromLeft as="p" className="lead" delay={0.6}>
          Anime discovery and streaming on Android, built on the same API as the SakugaVault website.
        </FromLeft>
        <Tags />
        <FromLeft className="byline" delay={1.4}>
          <strong>Travis Eweka · Zuheb Mohamud</strong>
          <span>COMP3074 Mobile Application Development I · Fall 2026</span>
        </FromLeft>
        <FromLeft className="scroll-cue" delay={2}>Scroll, swipe or press ↓</FromLeft>
      </div>
      <PhoneStack />
    </div>
  )
}
