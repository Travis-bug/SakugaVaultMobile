import { motion } from 'motion/react'
import { Phone, Typewriter, WaveTitle, asset, chainEnd, chainMotion, useChainStep, useSlide, useZoom } from '../components/kit.jsx'

// Short recordings of the app running on the emulator against the real back end.
const SCREENS = [
  { clip: 'clips/signin', name: 'Sign in', cap: 'Same account as the website' },
  { clip: 'clips/home', name: 'Home', cap: 'Hero, Continue Watching, genre rows' },
  { clip: 'clips/search', name: 'Search', cap: '300 ms debounce, genre chips' },
  { clip: 'clips/title', name: 'Title page', cap: 'Player, episode pills, comments' },
]
const START = 0.5

export default function DemoSlide() {
  const { on } = useSlide()
  const zoom = useZoom()
  const [refs, step] = useChainStep(SCREENS.length, 'x')
  const landed = chainEnd(SCREENS.length, START, 0, true)
  return (
    <>
      <WaveTitle text="Live catalog, real accounts" />
      <div className="screens four" data-focal>
        {SCREENS.map((s, k) => {
          // Sign in pops up from a pixel; each next screen flows out of the one before.
          const m = chainMotion({ k, n: SCREENS.length, step, on, axis: 'x', start: START, firstPop: true })
          const poster = asset(`${s.clip}.webp`)
          const video = asset(`${s.clip}.mp4`)
          return (
            <motion.figure key={s.name} ref={(el) => (refs.current[k] = el)} className="screen" style={{ zIndex: SCREENS.length - k }} initial={false} {...m}>
              <Phone src={poster} video={video} clipDelay={landed} alt={`${s.name} recording. Tap to enlarge`}
                onClick={() => zoom({ src: poster, video, alt: `${s.name}` })} />
              <figcaption>
                <strong>{s.name}</strong>
                <Typewriter as="span" className="cap" delay={landed + k * 0.3} text={s.cap} />
              </figcaption>
            </motion.figure>
          )
        })}
      </div>
    </>
  )
}
