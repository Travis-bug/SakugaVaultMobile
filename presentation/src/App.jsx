import { useCallback, useEffect, useRef, useState } from 'react'
import { AnimatePresence, MotionConfig, motion, useInView, useMotionValue, useSpring } from 'motion/react'
import { GO, SlideCtx, ZoomCtx } from './components/kit.jsx'
import TitleSlide from './slides/TitleSlide.jsx'
import IdeaSlide from './slides/IdeaSlide.jsx'
import ArchitectureSlide from './slides/ArchitectureSlide.jsx'
import DemoSlide from './slides/DemoSlide.jsx'
import EpisodesSlide from './slides/EpisodesSlide.jsx'
import OfflineSlide from './slides/OfflineSlide.jsx'
import TabletSlide from './slides/TabletSlide.jsx'
import TestingSlide from './slides/TestingSlide.jsx'
import LimitsSlide from './slides/LimitsSlide.jsx'
import ClosingSlide from './slides/ClosingSlide.jsx'

const SLIDES = [
  { id: 'intro', label: 'SakugaVault Mobile', C: TitleSlide },
  { id: 'idea', label: 'The idea', C: IdeaSlide },
  { id: 'architecture', label: 'Architecture', C: ArchitectureSlide },
  { id: 'demo', label: 'Live demo', C: DemoSlide },
  { id: 'episodes', label: 'Episodes', C: EpisodesSlide },
  { id: 'offline', label: 'Offline mode', C: OfflineSlide },
  { id: 'tablet', label: 'Tablet', C: TabletSlide },
  { id: 'testing', label: 'Testing', C: TestingSlide },
  { id: 'limits', label: 'Known limitations', C: LimitsSlide },
  { id: 'thanks', label: 'Thank you', C: ClosingSlide },
]

// What the glow can move to when it is tapped.
const FOCUSABLE = '[data-focal], .card, .phone, .picker, .flip, .bar-row, .wf-wrap, .stack-pill'

function Slide({ index, id, onVisible, children }) {
  const ref = useRef(null)
  const on = useInView(ref, { amount: 0.55 })
  const [lit, setLit] = useState(false)
  const gx = useMotionValue(0)
  const gy = useMotionValue(0)
  const x = useSpring(gx, { stiffness: 50, damping: 18 })
  const y = useSpring(gy, { stiffness: 50, damping: 18 })
  useEffect(() => { if (on) onVisible(index) }, [on, index, onVisible])

  const moveTo = useCallback((el, jump) => {
    const s = ref.current.getBoundingClientRect()
    const r = el.getBoundingClientRect()
    const cx = r.left - s.left + r.width / 2
    const cy = r.top - s.top + r.height / 2
    if (jump) { x.jump(cx); y.jump(cy) }
    gx.set(cx)
    gy.set(cy)
  }, [gx, gy, x, y])

  // The glow sits behind the slide's focal point ([data-focal]); slides without one get none.
  useEffect(() => {
    const focal = ref.current.querySelector('[data-focal]')
    setLit(!!focal)
    if (!focal || !on) return
    moveTo(focal, true)
    const t = setTimeout(() => moveTo(focal), 1800) // after the build has settled
    const ro = new ResizeObserver(() => moveTo(focal))
    ro.observe(ref.current)
    return () => { clearTimeout(t); ro.disconnect() }
  }, [on, moveTo])

  const follow = (e) => {
    if (!lit) return
    const el = e.target.closest?.(FOCUSABLE)
    if (el && ref.current.contains(el)) moveTo(el)
  }

  return (
    <section ref={ref} id={id} className="slide" aria-label={`Slide ${index + 1} of ${SLIDES.length}`} onPointerDown={follow}>
      {lit && (
        <motion.div className="glow" aria-hidden="true" style={{ x, y }} initial={false}
          animate={{ opacity: on ? 1 : 0, scale: on ? 1 : 0.7 }} transition={{ duration: 1.2, ease: GO }} />
      )}
      <SlideCtx.Provider value={{ on, index }}>
        <div className="slide-inner">{children}</div>
      </SlideCtx.Provider>
    </section>
  )
}

export default function App() {
  const [current, setCurrent] = useState(0)
  const [zoom, setZoom] = useState(null)
  const onVisible = useCallback((i) => setCurrent(i), [])

  const go = useCallback((i) => {
    const n = Math.max(0, Math.min(SLIDES.length - 1, i))
    document.getElementById(SLIDES[n].id)?.scrollIntoView({ behavior: 'smooth' })
  }, [])

  useEffect(() => {
    const onKey = (e) => {
      if (zoom) { if (e.key === 'Escape') setZoom(null); return }
      if (e.target.closest?.('input, textarea')) return
      if (['ArrowDown', 'PageDown', 'ArrowRight'].includes(e.key) || (e.key === ' ' && !e.shiftKey)) { e.preventDefault(); go(current + 1) }
      if (['ArrowUp', 'PageUp', 'ArrowLeft'].includes(e.key) || (e.key === ' ' && e.shiftKey)) { e.preventDefault(); go(current - 1) }
      if (e.key === 'Home') { e.preventDefault(); go(0) }
      if (e.key === 'End') { e.preventDefault(); go(SLIDES.length - 1) }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [current, go, zoom])

  return (
    <MotionConfig reducedMotion="user">
      <ZoomCtx.Provider value={setZoom}>
        <main className="deck">
          {SLIDES.map(({ id, C }, i) => (
            <Slide key={id} id={id} index={i} onVisible={onVisible}>
              <C />
            </Slide>
          ))}
        </main>

        <nav className="dots" aria-label="Slides">
          {SLIDES.map((s, i) => (
            <button key={s.id} type="button" className={`dot ${i === current ? 'on' : ''}`} onClick={() => go(i)} aria-label={`${i + 1}. ${s.label}`} aria-current={i === current}>
              <span className="dot-label">{s.label}</span>
            </button>
          ))}
        </nav>

        <div className="counter" aria-live="polite">
          <motion.span key={current} initial={{ y: 12, opacity: 0 }} animate={{ y: 0, opacity: 1 }} transition={{ duration: 0.45, ease: GO }}>
            {current + 1}
          </motion.span>
          <span className="counter-of"> / {SLIDES.length}</span>
        </div>

        <AnimatePresence>
          {zoom && (
            <motion.div className="zoom" onClick={() => setZoom(null)} initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.25 }} role="dialog" aria-label={zoom.alt}>
              {(() => {
                const Media = zoom.video ? motion.video : motion.img
                const media = zoom.video
                  ? { src: zoom.video, poster: zoom.src, autoPlay: true, muted: true, loop: true, playsInline: true, 'aria-label': zoom.alt }
                  : { src: zoom.src, alt: zoom.alt }
                return (
                  <Media
                    {...media}
                    initial={{ scale: 0.6, y: 40, opacity: 0 }}
                    animate={{ scale: 1, y: 0, opacity: 1 }}
                    exit={{ scale: 0.7, y: 30, opacity: 0, transition: { duration: 0.2, ease: [0.5, 0, 0.75, 0] } }}
                    transition={{ duration: 0.6, ease: GO }}
                  />
                )
              })()}
              <motion.p initial={{ opacity: 0 }} animate={{ opacity: 1, transition: { delay: 0.3 } }} className="zoom-hint">{zoom.alt} · tap anywhere to close</motion.p>
            </motion.div>
          )}
        </AnimatePresence>
      </ZoomCtx.Provider>
    </MotionConfig>
  )
}
