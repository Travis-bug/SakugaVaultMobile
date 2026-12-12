import { motion } from 'motion/react'
import { FiGithub } from 'react-icons/fi'
import { Eyebrow, FromLeft, Phone, Pop, WaveTitle, asset, useZoom } from '../components/kit.jsx'

export default function ClosingSlide() {
  const zoom = useZoom()
  return (
    <div className="grid-title">
      <div>
        <Eyebrow>Sakuga Vault</Eyebrow>
        <WaveTitle as="h2" className="display" text="Thank you" />
        <FromLeft as="p" className="lead" delay={0.7}>Questions?</FromLeft>
        <FromLeft delay={1}>
          <motion.a className="gh" href="https://github.com/Travis-bug/SakugaVaultMobile" target="_blank" rel="noreferrer" whileHover={{ x: 6 }} whileTap={{ scale: 0.97 }}>
            <FiGithub /> github.com/Travis-bug/SakugaVaultMobile
          </motion.a>
        </FromLeft>
        <FromLeft className="byline" delay={1.2}>
          <strong>Travis Eweka · Zuheb Mohamud</strong>
          <span>COMP3074 · Fall 2026</span>
        </FromLeft>
      </div>
      <Pop delay={0.5} className="closing-phone">
        <Phone src={asset('shots/playing.webp')} alt="Title page playing an episode. Tap to enlarge" onClick={() => zoom({ src: asset('shots/playing.webp'), alt: 'Title page playing an episode' })} />
      </Pop>
    </div>
  )
}
