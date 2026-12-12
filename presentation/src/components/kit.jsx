// Shared motion pieces for every slide.
import { createContext, useContext, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { motion, useMotionValue, useSpring } from 'motion/react'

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
                animate={on ? { opacity: 1, x: 0, filter: 'blur(0px)' } : { opacity: 0, x: -30, filter: 'blur(6px)' }}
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

export function Phone({ src, alt, className = '', onClick, children, tilt = 12, ...rest }) {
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
      <img src={src} alt="" draggable={false} />
      {children}
    </motion.button>
  )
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

export function chainMotion({ k, n, step, on, axis, start, stepDur, firstPop }) {
  const P = Math.max(n - 1, 1)
  const pos = Array.from({ length: P + 1 }, (_, p) => -Math.max(0, k - p) * step + Math.max(0, k - p) * 7)
  const scl = Array.from({ length: P + 1 }, (_, p) => 1 - Math.max(0, k - p) * 0.04)
  const times = pos.map((_, p) => p / P)
  const ease = Array(P).fill(GO)
  if (!on) {
    return {
      animate: { [axis]: pos[0], scale: k === 0 && firstPop ? 0.004 : scl[0], opacity: 0 },
      transition: { duration: 0.2 },
    }
  }
  const unfoldAt = start + (firstPop ? 0.45 : 0.25)
  return {
    animate: { [axis]: pos, scale: k === 0 && firstPop ? 1 : scl, opacity: 1 },
    transition: {
      [axis]: { duration: stepDur * P, times, ease, delay: unfoldAt },
      scale: k === 0 && firstPop
        ? { type: 'spring', stiffness: 120, damping: 15, delay: start }
        : { duration: stepDur * P, times, ease, delay: unfoldAt },
      opacity: { duration: 0.3, delay: start },
    },
  }
}

// When the unfold has finished, for chaining the next animation.
export const chainEnd = (n, start, stepDur, firstPop) => start + (firstPop ? 0.45 : 0.25) + stepDur * Math.max(n - 1, 1)

/* ---------------- Water flowing through ---------------- */

// A layer that fills a card like water, then settles to a soft tint.
export function Liquid({ delay = 0, dir = 'down', settle = 0.28 }) {
  const { on } = useSlide()
  const closed = dir === 'down' ? 'inset(0% 0% 100% 0%)' : 'inset(0% 100% 0% 0%)'
  return (
    <motion.span
      className={`liquid liquid-${dir}`}
      aria-hidden="true"
      initial={false}
      animate={on ? { clipPath: 'inset(0% 0% 0% 0%)', opacity: [1, 1, settle] } : { clipPath: closed, opacity: 1 }}
      transition={on
        ? { clipPath: { duration: 0.5, ease: [0.45, 0, 0.55, 1], delay }, opacity: { duration: 1.3, times: [0, 0.45, 1], delay } }
        : { duration: 0 }}
    />
  )
}

/* ---------------- Zoom ---------------- */

export const ZoomCtx = createContext(() => {})
export const useZoom = () => useContext(ZoomCtx)
