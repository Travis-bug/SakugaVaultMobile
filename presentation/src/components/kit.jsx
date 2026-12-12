// Shared motion pieces for every slide.
import { createContext, useContext, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { motion, useMotionValue, useReducedMotion, useSpring } from 'motion/react'

// "Fast to go, slow to arrive" — the same feel as the app's father pills.
export const GO = [0.16, 1, 0.3, 1]
// "Fast to go, fast to arrive" — quick colour swaps.
export const SNAP = { duration: 0.14, ease: 'linear' }
export const ACCEL = [0.5, 0, 0.75, 0]

// Each slide tells its children whether it is on screen, so builds replay on every visit.
export const SlideCtx = createContext({ on: false, index: 0 })
export const useSlide = () => useContext(SlideCtx)

export const asset = (p) => `${import.meta.env.BASE_URL}${p}`

/* ---------------- Text ---------------- */

export function Eyebrow({ children, delay = 0 }) {
  const { on } = useSlide()
  return (
    <motion.p
      className="eyebrow"
      initial={false}
      animate={on ? { opacity: 1, x: 0, letterSpacing: '0.32em' } : { opacity: 0, x: -16, letterSpacing: '0.6em' }}
      transition={{ duration: 0.8, ease: GO, delay: on ? delay : 0 }}
    >
      {children}
    </motion.p>
  )
}

// Title that fades in from the left, then a gentle wave runs left to right.
// Hover (or tap) sends the wave through again.
export function WaveTitle({ text, delay = 0.1, as = 'h2', className = '' }) {
  const { on } = useSlide()
  const [wave, setWave] = useState(0)
  const Tag = motion[as]
  let i = 0
  const words = text.split(' ')
  return (
    <Tag
      className={`wave ${className}`}
      aria-label={text}
      onHoverStart={() => on && setWave((w) => w + 1)}
      onTap={() => on && setWave((w) => w + 1)}
    >
      {words.map((word, wi) => (
        <span className="wave-word" key={wi} aria-hidden="true">
          {Array.from(word).map((ch) => {
            const k = i++
            return (
              <motion.span
                key={k}
                className="wave-letter"
                initial={false}
                animate={on ? { opacity: 1, x: 0 } : { opacity: 0, x: -30 }}
                transition={{ duration: 0.7, ease: GO, delay: on ? delay + k * 0.026 : 0 }}
              >
                <motion.span
                  className="wave-inner"
                  key={`${wave}-${on}`}
                  initial={{ y: 0 }}
                  animate={on ? { y: [0, -11, 3, 0] } : { y: 0 }}
                  transition={{ duration: 0.75, ease: 'easeInOut', times: [0, 0.4, 0.75, 1], delay: (wave ? 0 : delay + 0.45) + k * 0.034 }}
                >
                  {ch}
                </motion.span>
              </motion.span>
            )
          })}
          {wi < words.length - 1 && <span className="wave-space"> </span>}
        </span>
      ))}
    </Tag>
  )
}

// Typing caption (a real <figcaption> by default).
export function Typewriter({ text, delay = 0, speed = 26, as: Tag = 'figcaption', className = '' }) {
  const { on } = useSlide()
  const [n, setN] = useState(0)
  useEffect(() => {
    if (!on) { setN(0); return }
    let i = 0
    let iv
    const t = setTimeout(() => {
      iv = setInterval(() => {
        i += 1
        setN(i)
        if (i >= text.length) clearInterval(iv)
      }, speed)
    }, delay * 1000)
    return () => { clearTimeout(t); clearInterval(iv) }
  }, [on, text, delay, speed])
  return (
    <Tag className={`typed ${className}`} aria-label={text}>
      <span aria-hidden="true">{text.slice(0, n)}</span>
      <span className={`caret ${n >= text.length ? 'done' : ''}`} aria-hidden="true" />
    </Tag>
  )
}

// Fade-and-slide in from the left, for lists and paragraphs.
export function FromLeft({ children, delay = 0, as = 'div', className = '', ...rest }) {
  const { on } = useSlide()
  const Tag = motion[as]
  return (
    <Tag
      className={className}
      initial={false}
      animate={on ? { opacity: 1, x: 0 } : { opacity: 0, x: -40 }}
      transition={{ duration: 0.7, ease: GO, delay: on ? delay : 0 }}
      {...rest}
    >
      {children}
    </Tag>
  )
}

/* ---------------- Pop from a pixel ---------------- */

// Starts so small it reads as a single pixel, then gently expands outward.
export function Pop({ children, delay = 0, className = '', as = 'div', ...rest }) {
  const { on } = useSlide()
  const Tag = motion[as]
  return (
    <Tag
      className={className}
      initial={false}
      animate={on ? { scale: 1, opacity: 1, borderRadius: undefined } : { scale: 0.004, opacity: 0 }}
      transition={on ? { type: 'spring', stiffness: 110, damping: 15, mass: 0.9, delay } : { duration: 0.2 }}
      {...rest}
    >
      {children}
    </Tag>
  )
}

/* ---------------- Phone screenshot with tilt ---------------- */

// A screen recording inside a phone. It plays from the start each time its slide comes
// into view and pauses when it leaves; with reduced motion it shows the poster still.
export function Clip({ src, poster, delay = 0 }) {
  const { on } = useSlide()
  const ref = useRef(null)
  const still = useReducedMotion()
  useEffect(() => {
    const v = ref.current
    if (!v) return
    if (!on || still) { v.pause(); return }
    v.currentTime = 0
    const t = setTimeout(() => v.play().catch(() => {}), delay * 1000)
    return () => clearTimeout(t)
  }, [on, still, delay])
  return <video ref={ref} src={src} poster={poster} muted loop playsInline preload="auto" aria-hidden="true" />
}

export function Phone({ src, alt, className = '', onClick, children, tilt = 12, video = null, clipDelay = 0, ...rest }) {
  const rx = useMotionValue(0)
  const ry = useMotionValue(0)
  const srx = useSpring(rx, { stiffness: 180, damping: 18 })
  const sry = useSpring(ry, { stiffness: 180, damping: 18 })
  const move = (e) => {
    if (e.pointerType === 'touch') return
    const r = e.currentTarget.getBoundingClientRect()
    ry.set(((e.clientX - r.left) / r.width - 0.5) * tilt)
    rx.set(-((e.clientY - r.top) / r.height - 0.5) * tilt)
  }
  const leave = () => { rx.set(0); ry.set(0) }
  return (
    <motion.button
      type="button"
      className={`phone ${className}`}
      style={{ rotateX: srx, rotateY: sry }}
      onPointerMove={move}
      onPointerLeave={leave}
      whileHover={{ y: -6 }}
      whileTap={{ scale: 0.96 }}
      onClick={onClick}
      aria-label={alt}
      {...rest}
    >
      {video ? <Clip src={video} poster={src} delay={clipDelay} /> : <img src={src} alt="" draggable={false} />}
      {children}
    </motion.button>
  )
}

/* ---------------- Edge fade for sideways rows ---------------- */

// Sets --fl and --fr (0 to 1) on a scrolling row: how much its left and right edges should
// fade, based on how far there is left to scroll that way. The .edge-fade mask reads them.
export function useEdgeFade(fade = 36) {
  const ref = useRef(null)
  useEffect(() => {
    const el = ref.current
    if (!el) return
    const update = () => {
      const max = el.scrollWidth - el.clientWidth
      el.style.setProperty('--fl', Math.min(1, el.scrollLeft / fade).toFixed(3))
      el.style.setProperty('--fr', Math.min(1, Math.max(0, max - el.scrollLeft) / fade).toFixed(3))
    }
    update()
    el.addEventListener('scroll', update, { passive: true })
    const ro = new ResizeObserver(update)
    ro.observe(el)
    Array.from(el.children).forEach((c) => ro.observe(c))
    return () => { el.removeEventListener('scroll', update); ro.disconnect() }
  }, [fade])
  return ref
}

/* ---------------- Unfolding chain ---------------- */

// Items start folded into the first one (the "parent"). On build, item 1 drops out of
// the parent, item 2 out of item 1, and so on. axis 'y' stacks down, 'x' runs right.
export function useChainStep(count, axis = 'y') {
  const refs = useRef([])
  const [step, setStep] = useState(0)
  useLayoutEffect(() => {
    const measure = () => {
      const a = refs.current[0]
      const b = refs.current[1]
      if (!a || !b) return
      setStep(axis === 'y' ? b.offsetTop - a.offsetTop : b.offsetLeft - a.offsetLeft)
    }
    measure()
    const ro = new ResizeObserver(measure)
    if (refs.current[0]?.parentElement) ro.observe(refs.current[0].parentElement)
    return () => ro.disconnect()
  }, [count, axis])
  return [refs, step]
}

// One smooth move per item (no stop at each step), staggered so each item still
// leaves from under the one before it. Reads as a single fluid unfold.
export const UNFOLD = 0.8
export const UNFOLD_GAP = 0.085
export function chainMotion({ k, n, step, on, axis, start, firstPop }) {
  const folded = -k * step + k * 6
  const foldScale = 1 - k * 0.035
  if (!on) {
    return {
      animate: { [axis]: folded, scale: k === 0 && firstPop ? 0.004 : foldScale, opacity: 0 },
      transition: { duration: 0.2 },
    }
  }
  const unfoldAt = start + (firstPop ? 0.4 : 0.2) + k * UNFOLD_GAP
  return {
    animate: { [axis]: 0, scale: 1, opacity: 1 },
    transition: {
      [axis]: { duration: UNFOLD, ease: GO, delay: unfoldAt },
      scale: k === 0 && firstPop
        ? { type: 'spring', stiffness: 120, damping: 16, delay: start }
        : { duration: UNFOLD, ease: GO, delay: unfoldAt },
      opacity: { duration: 0.3, delay: start },
    },
  }
}

// When the unfold has (nearly) settled, for chaining the next animation.
export const chainEnd = (n, start, _stepDur, firstPop) => start + (firstPop ? 0.4 : 0.2) + (n - 1) * UNFOLD_GAP + UNFOLD * 0.6

/* ---------------- Water flowing through ---------------- */

// A soft sheet that runs down a card like water down a wall, then settles to a faint tint.
// Call it with consecutive delays/durations for neighbouring cards so it reads as one flow.
export function Liquid({ delay = 0, duration = 0.5, settle = 0.55, strong = false }) {
  const { on } = useSlide()
  return (
    <span className={`liquid ${strong ? 'strong' : ''}`} aria-hidden="true">
      <motion.span
        className="liquid-sheet"
        initial={false}
        animate={on ? { y: '0%', opacity: [1, 1, settle] } : { y: '-101%', opacity: 1 }}
        transition={on
          ? { y: { duration, ease: 'linear', delay }, opacity: { duration: duration + 1.2, times: [0, 0.35, 1], delay } }
          : { duration: 0 }}
      />
    </span>
  )
}

/* ---------------- Zoom ---------------- */

export const ZoomCtx = createContext(() => {})
export const useZoom = () => useContext(ZoomCtx)
