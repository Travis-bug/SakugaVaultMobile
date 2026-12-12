import { useCallback, useEffect, useRef, useState } from 'react'
import { AnimatePresence, MotionConfig, motion, useInView } from 'motion/react'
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

function Slide({ index, id, onVisible, children }) {
  const ref = useRef(null)
  const on = useInView(ref, { amount: 0.55 })
  useEffect(() => { if (on) onVisible(index) }, [on, index, onVisible])
  return (
    <section ref={ref} id={id} className="slide" aria-label={`Slide ${index + 1} of ${SLIDES.length}`}>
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
              <motion.img
                src={zoom.src}
                alt={zoom.alt}
                initial={{ scale: 0.6, y: 40, opacity: 0 }}
                animate={{ scale: 1, y: 0, opacity: 1 }}
                exit={{ scale: 0.7, y: 30, opacity: 0, transition: { duration: 0.2, ease: [0.5, 0, 0.75, 0] } }}
                transition={{ duration: 0.6, ease: GO }}
              />
              <motion.p initial={{ opacity: 0 }} animate={{ opacity: 1, transition: { delay: 0.3 } }} className="zoom-hint">{zoom.alt} · tap anywhere to close</motion.p>
            </motion.div>
          )}
        </AnimatePresence>
      </ZoomCtx.Provider>
    </MotionConfig>
  )
}
