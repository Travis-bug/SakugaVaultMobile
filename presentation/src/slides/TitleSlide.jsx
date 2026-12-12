import { useLayoutEffect, useRef, useState } from 'react'
import { motion, useAnimate } from 'motion/react'
import { GO, FromLeft, Phone, WaveTitle, asset, useSlide } from '../components/kit.jsx'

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
    <div className="stack" data-focal aria-label="App screenshots. Tap one to bring it to the front.">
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
    </div>
  )
}

// The tech tags fold into one "Stack" pill. Tapping it works like the app's father
// pills: a pop shake, then the tags slide out from it (fast to leave, slow to arrive);
// tapping again gathers them back in.
function Tags() {
  const { on } = useSlide()
  const [scope, animate] = useAnimate()
  const stackRef = useRef(null)
  const tagRefs = useRef([])
  const [open, setOpen] = useState(false)
  const busy = useRef(false)

  const gatherOffsets = () => {
    const c = stackRef.current.offsetLeft + stackRef.current.offsetWidth / 2
    return tagRefs.current.map((el) => c - (el.offsetLeft + el.offsetWidth / 2))
  }

  // start (and reset) folded into the Stack pill
  useLayoutEffect(() => {
    if (!tagRefs.current[0]) return
    const dx = gatherOffsets()
    tagRefs.current.forEach((el, j) => animate(el, { x: dx[j], scale: 0.55, opacity: 0 }, { duration: 0 }))
    setOpen(false)
  }, [on, animate])

  const toggle = () => {
    if (busy.current) return
    busy.current = true
    const dx = gatherOffsets()
    animate(stackRef.current, { scale: [1, 1.14, 0.97, 1.02, 1], rotate: [0, -4, 3.5, -2, 1, 0] }, { duration: 0.38 })
    tagRefs.current.forEach((el, j) => {
      if (!open) animate(el, { x: [dx[j], 0], scale: [0.55, 1], opacity: [0, 1] }, { duration: 0.42, ease: GO, delay: 0.12 + j * 0.05 })
      else animate(el, { x: dx[j], scale: 0.55, opacity: 0 }, { duration: 0.28, ease: [0.25, 1, 0.5, 1], delay: (TAGS.length - 1 - j) * 0.03 })
    })
    setOpen(!open)
    setTimeout(() => { busy.current = false }, 600)
  }

  return (
    <motion.div ref={scope} className="tags stack-tags" initial={false}
      animate={on ? { opacity: 1, scale: 1 } : { opacity: 0, scale: 0.6 }}
      transition={on ? { type: 'spring', stiffness: 140, damping: 16, delay: 0.9 } : { duration: 0.15 }}>
      <button type="button" ref={stackRef} className={`pill stack-pill ${open ? 'open' : ''}`} onClick={toggle} aria-expanded={open}>
        Stack
      </button>
      {TAGS.map((t, k) => (
        <span key={t} ref={(el) => (tagRefs.current[k] = el)} className="pill tag" aria-hidden={!open}>{t}</span>
      ))}
    </motion.div>
  )
}

export default function TitleSlide() {
  return (
    <div className="grid-title">
      <div>
        <WaveTitle as="h1" className="display" text="SakugaVault Mobile" />
        <FromLeft as="p" className="lead" delay={0.6}>
          Anime discovery and streaming on Android, built on the same API as the SakugaVault website.
        </FromLeft>
        <Tags />
        <FromLeft className="byline" delay={1.4}>
          <strong>Travis Eweka · Zuheb Mohamud</strong>
          <span>COMP3074 Mobile Application Development I · Fall 2026</span>
        </FromLeft>
      </div>
      <PhoneStack />
    </div>
  )
}
