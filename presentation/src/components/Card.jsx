import { motion } from 'motion/react'
import { GO, Liquid } from './kit.jsx'

const IDLE = { backgroundColor: '#1A2130', borderColor: 'rgba(255,255,255,0.10)' }
const PICKED = { backgroundColor: '#3A2618', borderColor: '#FF8844' }

// A clickable card. Its colour change is "fast to go, slow to arrive".
// liquid: delay (s) for the water fill, or null for none.
export function Card({ selected = false, onSelect, liquid = null, liquidDir = 'down', className = '', children, ...rest }) {
  return (
    <motion.button
      type="button"
      className={`card ${selected ? 'is-picked' : ''} ${className}`}
      aria-pressed={selected}
      onClick={onSelect}
      initial={false}
      animate={selected ? PICKED : IDLE}
      whileHover={{ y: -4, boxShadow: '0 18px 40px -18px rgba(255,136,68,0.45)' }}
      whileTap={{ scale: 0.97 }}
      transition={{ duration: 0.65, ease: GO }}
      {...rest}
    >
      {liquid !== null && <Liquid delay={liquid} dir={liquidDir} />}
      <span className="card-body">{children}</span>
    </motion.button>
  )
}

export function IconBadge({ icon: Icon, size = 44 }) {
  return (
    <span className="badge" style={{ width: size, height: size }} aria-hidden="true">
      <Icon size={size * 0.46} />
    </span>
  )
}
