import { useEffect, useState } from 'react'
import { animate, motion } from 'motion/react'
import { GO, Eyebrow, FromLeft, Pop, Typewriter, WaveTitle, useSlide } from '../components/kit.jsx'

const SUITES = [
  { name: 'Unit (JVM)', n: 49, about: 'API errors, DTO mapping, episode labels and ranges, offline caches, the WorkManager retry.' },
  { name: 'Room database', n: 25, about: 'Watchlist, saved Home feed and history DAOs, and the v1 to v2 migration.' },
  { name: 'Live back end', n: 11, about: 'Register, sign in, home, search, progress, profile, watchlist and token refresh against the real API.' },
  { name: 'Espresso screens', n: 8, about: 'Login checks, tab navigation, My Watchlist and the Demo videos switch.' },
]
const MAX = 52

function Count({ to, delay, className }) {
  const { on } = useSlide()
  const [v, setV] = useState(0)
  useEffect(() => {
    if (!on) { setV(0); return }
    const c = animate(0, to, { duration: 1.4, ease: GO, delay, onUpdate: (x) => setV(Math.round(x)) })
    return () => c.stop()
  }, [on, to, delay])
  return <span className={className}>{v}</span>
}

export default function TestingSlide() {
  const { on } = useSlide()
  const [picked, setPicked] = useState(0)
  return (
    <>
      <Eyebrow>Testing</Eyebrow>
      <WaveTitle text="93 tests, all passing" />
      <div className="testing">
        <div className="stats">
          {[[93, 'tests passed', true], [0, 'failed or skipped'], [0, 'lint errors']].map(([n, l, hot], i) => (
            <Pop key={l} delay={0.5 + i * 0.18} className="stat">
              <Count to={n} delay={0.6 + i * 0.18} className={`stat-n ${hot ? 'hot' : ''}`} />
              <span className="muted">{l}</span>
            </Pop>
          ))}
        </div>
        <div className="bars-card">
          <FromLeft as="h3" delay={0.7}>Tests by suite</FromLeft>
          <div className="bars" role="list">
            {SUITES.map((s, i) => (
              <motion.button key={s.name} type="button" role="listitem" className={`bar-row ${picked === i ? 'on' : ''}`}
                onClick={() => setPicked(i)} onHoverStart={() => setPicked(i)} onFocus={() => setPicked(i)}
                whileTap={{ scale: 0.98 }}>
                <span className="bar-name">{s.name}</span>
                <span className="bar-track">
                  <motion.span className="bar-fill" initial={false}
                    animate={{ width: on ? `${(s.n / MAX) * 100}%` : '0%' }}
                    transition={{ duration: 1.1, ease: GO, delay: on ? 0.9 + i * 0.15 : 0 }} />
                  <motion.span className="bar-n" initial={false} animate={{ opacity: on ? 1 : 0 }} transition={{ delay: on ? 1.5 + i * 0.15 : 0 }}>{s.n}</motion.span>
                </span>
              </motion.button>
            ))}
          </div>
          <div className="detail">
            <Typewriter key={picked} as="p" speed={12} delay={0.05} text={SUITES[picked].about} />
          </div>
        </div>
      </div>
      <FromLeft as="p" className="note" delay={1.6}>Expected and actual results for every test are in docs/TESTING.md.</FromLeft>
    </>
  )
}
