import { useState } from 'react'
import { motion } from 'motion/react'
import { FiDatabase, FiPlayCircle } from 'react-icons/fi'
import { Liquid, Pop, Typewriter, WaveTitle, chainMotion, useChainStep, useSlide } from '../components/kit.jsx'
import { Card, IconBadge } from '../components/Card.jsx'

const LAYERS = [
  { name: 'Screens', text: 'Activities and fragments: Login, Home, Search, Title page, Profile, Watchlist', inside: 'LoginActivity · MainActivity · HomeFragment · SearchFragment · WatchActivity · ProfileFragment' },
  { name: 'Services', text: 'AppServices hands out one service per area, mirroring the back end', inside: 'AuthService · CatalogService · WatchHistoryService · ProfileService · WatchListService' },
  { name: 'API client', text: 'Retrofit and OkHttp; adds the token and refreshes it on a 401', inside: 'SakugaVaultApi · AuthInterceptor · TokenRefreshAuthenticator · PersistentCookieJar' },
  { name: 'SakugaVault API', text: 'ASP.NET Core back end, shared with the website', inside: '/api/auth · /api/catalog · /api/watch · /api/profile' },
]
const SIDES = [
  { name: 'Room database', icon: FiDatabase, text: 'Watchlist, plus saved copies of Home and history for offline use', inside: 'Tables: Title · Metadata · CachedHomeItem · CachedHistoryEntry (schema v2)' },
  { name: 'Media3 player', icon: FiPlayCircle, text: 'ExoPlayer with seek, subtitles and full screen; progress saved every 15 s', inside: 'PlayerFactory · DemoVideos · PlaybackPrefs · resolve-playback endpoint' },
]
const START = 0.55
// Water runs down the column like down a wall: card, pipe, card, pipe... back to back,
// starting just after the cards begin to unfold.
const FLOW = START + 0.35
const CARD_T = 0.42
const PIPE_T = 0.14
const flowAt = (k) => FLOW + k * (CARD_T + PIPE_T)

export default function ArchitectureSlide() {
  const { on } = useSlide()
  const [refs, step] = useChainStep(LAYERS.length, 'y')
  const [picked, setPicked] = useState(null)
  const all = [...LAYERS, ...SIDES]
  const detail = picked === null ? null : all[picked]
  const sidesAt = FLOW + 0.9
  return (
    <>
      <WaveTitle text="How the app is built" />
      <div className="arch">
        <div className="layers" data-focal>
          {LAYERS.map((l, k) => {
            const m = chainMotion({ k, n: LAYERS.length, step, on, axis: 'y', start: START })
            return (
              <motion.div key={l.name} ref={(el) => (refs.current[k] = el)} className="layer" style={{ zIndex: LAYERS.length - k }} initial={false} {...m}>
                <Card selected={picked === k} onSelect={() => setPicked(picked === k ? null : k)} liquid={{ delay: flowAt(k), duration: CARD_T }} className="layer-card">
                  <span className="pill pill-static">{l.name}</span>
                  <span className="layer-text">{l.text}</span>
                </Card>
                {k < LAYERS.length - 1 && (
                  <span className="pipe" aria-hidden="true">
                    <Liquid delay={flowAt(k) + CARD_T} duration={PIPE_T} settle={0.8} strong />
                  </span>
                )}
              </motion.div>
            )
          })}
        </div>
        <div className="sides">
          {SIDES.map((s, i) => (
            <Pop key={s.name} delay={on ? sidesAt + i * 0.2 : 0}>
              <Card selected={picked === LAYERS.length + i} onSelect={() => setPicked(picked === LAYERS.length + i ? null : LAYERS.length + i)} className="side-card">
                <span className="side-head"><IconBadge icon={s.icon} /><strong>{s.name}</strong></span>
                <span className="muted">{s.text}</span>
              </Card>
            </Pop>
          ))}
          <div className="detail" aria-live="polite">
            {detail
              ? <Typewriter key={picked} as="p" speed={14} text={`Inside ${detail.name}: ${detail.inside}`} />
              : <motion.p className="muted" initial={false} animate={{ opacity: on ? 1 : 0 }} transition={{ delay: on ? sidesAt + 0.6 : 0 }}>Tap any card to see what is inside it.</motion.p>}
          </div>
        </div>
      </div>
    </>
  )
}
