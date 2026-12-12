import { motion } from 'motion/react'
import { Eyebrow, FromLeft, Phone, Pop, Typewriter, WaveTitle, asset, chainEnd, chainMotion, useChainStep, useSlide, useZoom } from '../components/kit.jsx'

const SCREENS = [
  { src: 'shots/home.webp', name: 'Home', cap: 'Hero, Continue Watching, genre rows' },
  { src: 'shots/search.webp', name: 'Search', cap: '300 ms debounce, genre chips' },
  { src: 'shots/title.webp', name: 'Title page', cap: 'Player, episodes, comments' },
]
const STEPS = ['Sign in with a real account', 'Browse Home and search', 'Open a title and play', 'Progress appears on the website']
const START = 0.5
const STEP = 0.42

export default function DemoSlide() {
  const { on } = useSlide()
  const zoom = useZoom()
  const [refs, step] = useChainStep(SCREENS.length, 'x')
  const landed = chainEnd(SCREENS.length, START, STEP, true)
  return (
    <>
      <Eyebrow>Live demo</Eyebrow>
      <WaveTitle text="Live catalog, real accounts" />
      <div className="demo">
        <div className="screens">
          {SCREENS.map((s, k) => {
            // Home pops up from a pixel; Search flows out of Home, Title out of Search.
            const m = chainMotion({ k, n: SCREENS.length, step, on, axis: 'x', start: START, stepDur: STEP, firstPop: true })
            return (
              <motion.figure key={s.name} ref={(el) => (refs.current[k] = el)} className="screen" style={{ zIndex: SCREENS.length - k }} initial={false} {...m}>
                <Phone src={asset(s.src)} alt={`${s.name} screen. Tap to enlarge`} onClick={() => zoom({ src: asset(s.src), alt: `${s.name} screen` })} />
                <figcaption>
                  <strong>{s.name}</strong>
                  <Typewriter as="span" className="cap" delay={landed + k * 0.35} text={s.cap} />
                </figcaption>
              </motion.figure>
            )
          })}
        </div>
        <div className="demo-steps">
          <Pop delay={landed - 0.3} as="h3" className="accent-head">What to show</Pop>
          <ol className="steps">
            {STEPS.map((t, i) => (
              <FromLeft as="li" key={t} delay={landed + i * 0.14} whileHover={{ x: 8 }}>
                <span className="step-n">{i + 1}</span>{t}
              </FromLeft>
            ))}
          </ol>
        </div>
      </div>
    </>
  )
}
