import { useEffect, useRef, useState } from 'react'
import { AnimatePresence, motion, useAnimate } from 'motion/react'
import { ACCEL, GO, Phone, Typewriter, WaveTitle, asset, chainEnd, chainMotion, useChainStep, useEdgeFade, useSlide, useZoom } from '../components/kit.jsx'

// A working copy of the app's episode picker (EpisodePicker.java), for Naruto's 220 episodes.
const TOTAL = 220
const PAGE = 50
const PAGES = Array.from({ length: Math.ceil(TOTAL / PAGE) }, (_, p) => [p * PAGE + 1, Math.min(TOTAL, (p + 1) * PAGE)])
const holds = ([a, b], n) => n >= a && n <= b
const label = ([a, b], cur) => (holds([a, b], cur) ? `EP ${cur}` : `EP ${a}–${b}`)

function Picker() {
  const { on } = useSlide()
  const [scope, animate] = useAnimate()
  const pills = useRef([])
  const row = useEdgeFade()
  const [current, setCurrent] = useState(1)
  const [open, setOpen] = useState(null)
  const busy = useRef(false)

  // reset when the slide leaves the screen
  useEffect(() => {
    if (on) return
    setOpen(null)
    pills.current.forEach((el) => el && animate(el, { x: 0, scale: 1, opacity: 1, rotate: 0 }, { duration: 0 }))
  }, [on, animate])

  const offsets = (i) => {
    const sel = pills.current[i]
    const c = sel.offsetLeft + sel.offsetWidth / 2
    return pills.current.map((el) => c - (el.offsetLeft + el.offsetWidth / 2))
  }

  const openPage = (i) => {
    if (busy.current) return
    if (open === i) return close(i)
    busy.current = true
    const dx = offsets(i)
    setOpen(i)
    pills.current.forEach((el, j) => {
      if (j === i) {
        el.style.zIndex = 5
        animate(el, { scale: [1, 1.14, 0.97, 1.02, 1], rotate: [0, -4, 3.5, -2, 1, 0] }, { duration: 0.38, delay: 0.14 })
      } else {
        el.style.zIndex = 1
        animate(el, { x: dx[j], scale: 0.55, opacity: 0 }, { duration: 0.28, ease: [0.25, 1, 0.5, 1] })
      }
    })
    setTimeout(() => { busy.current = false }, 560)
  }

  const close = (i) => {
    busy.current = true
    setOpen(null) // the drawer retracts (exit animation)
    const sel = pills.current[i]
    setTimeout(() => {
      animate(sel, { scaleY: [1, 0.84, 1.09, 0.98, 1], scaleX: [1, 1.09, 0.96, 1.01, 1], y: [0, 2, -3, 0], rotate: [0, 2.5, -2, 0.8, 0] }, { duration: 0.3 })
      pills.current.forEach((el, j) => {
        if (j !== i) animate(el, { x: 0, scale: 1, opacity: 1 }, { duration: 0.34, ease: GO, delay: 0.04 })
      })
      setTimeout(() => { busy.current = false }, 420)
    }, 220)
  }

  const pick = (n) => {
    if (busy.current) return
    setCurrent(n)
    close(open)
  }

  const page = open === null ? null : PAGES[open]
  const eps = page ? Array.from({ length: Math.min(12, page[1] - page[0] + 1) }, (_, k) => page[0] + k) : []

  return (
    <div className="picker" ref={scope} data-focal>
      <div className="picker-head">
        <span>Naruto · 220 episodes</span>
        <span className="muted">Now playing <motion.b key={current} initial={{ y: -8, opacity: 0 }} animate={{ y: 0, opacity: 1 }} transition={{ duration: 0.4, ease: GO }}>EP {current}</motion.b></span>
      </div>
      <div className="fathers edge-fade" ref={row}>
        {PAGES.map((p, i) => {
          const hot = holds(p, current)
          return (
            <button
              key={i}
              type="button"
              ref={(el) => (pills.current[i] = el)}
              className={`father ${hot ? 'hot' : ''} ${open === i && !hot ? 'opened' : ''}`}
              onClick={() => openPage(i)}
              aria-expanded={open === i}
            >
              {label(p, current)}
            </button>
          )
        })}
      </div>
      <AnimatePresence>
        {page && (
          <motion.div
            className="drawer"
            key="drawer"
            initial={{ height: 0, opacity: 0, y: -12 }}
            animate={{ height: 'auto', opacity: 1, y: 0, transition: { duration: 0.34, ease: GO, delay: 0.21 } }}
            exit={{ height: 0, opacity: 0, y: -6, transition: { duration: 0.22, ease: ACCEL } }}
          >
            <div className="ep-grid">
              {eps.map((n) => (
                <motion.button key={n} type="button" className={`ep ${n === current ? 'now' : ''}`} onClick={() => pick(n)} whileHover={{ y: -2 }} whileTap={{ scale: 0.94 }}>
                  EP {n}
                </motion.button>
              ))}
            </div>
            <p className="load-more">Load more</p>
          </motion.div>
        )}
      </AnimatePresence>
      <p className="picker-tip muted">Try it: tap a range, pick an episode, tap the open range to close.</p>
    </div>
  )
}

const SHOTS = [
  { src: 'shots/pills.webp', alt: 'Episode pills, closed' },
  { src: 'shots/drawer.webp', alt: 'Drawer open on EP 51–100' },
  { src: 'shots/sheet.webp', alt: 'Load more sheet, video paused' },
]
const START = 0.6
const STEP = 0.36

export default function EpisodesSlide() {
  const { on } = useSlide()
  const zoom = useZoom()
  const [refs, step] = useChainStep(SHOTS.length, 'x')
  const landed = chainEnd(SHOTS.length, START, STEP, true)
  return (
    <>
      <WaveTitle text="Episodes in pills of 50" />
      <div className="episodes">
        <motion.div initial={false} animate={on ? { opacity: 1, x: 0 } : { opacity: 0, x: -40 }} transition={{ duration: 0.8, ease: GO, delay: on ? 0.4 : 0 }}>
          <Picker />
        </motion.div>
        <div className="mini-screens">
          {SHOTS.map((s, k) => {
            const m = chainMotion({ k, n: SHOTS.length, step, on, axis: 'x', start: START, firstPop: true })
            return (
              <motion.figure key={s.src} ref={(el) => (refs.current[k] = el)} className="screen small" style={{ zIndex: SHOTS.length - k }} initial={false} {...m}>
                <Phone src={asset(s.src)} alt={`${s.alt}. Tap to enlarge`} onClick={() => zoom({ src: asset(s.src), alt: s.alt })} />
                <Typewriter className="cap" delay={landed + k * 0.3} text={s.alt} />
              </motion.figure>
            )
          })}
        </div>
      </div>
    </>
  )
}
