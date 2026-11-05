// import { Link } from 'react-router-dom';
// import { motion, useReducedMotion } from 'framer-motion';
// import { Disclaimer } from '../components/Disclaimer';
// import { Button } from '../components/Button';
// import { config } from '../constants/config';

// const HIERARCHY_LEVELS = [
//   {
//     title: 'Presidential',
//     jurisdiction: 'National',
//     desc: 'Federation-wide mandate requiring multi-state dispersion and national popular vote count.',
//     icon: '🏛️',
//   },
//   {
//     title: 'Gubernatorial',
//     jurisdiction: 'State Level',
//     desc: '36 States executive mandate with constitutionally defined local government spread.',
//     icon: '🏢',
//   },
//   {
//     title: 'Senatorial District',
//     jurisdiction: 'District (3 per State + FCT)',
//     desc: '109 Senatorial districts representing senatorial zones across the Nigerian federation.',
//     icon: '⚖️',
//   },
//   {
//     title: 'House of Representatives',
//     jurisdiction: 'Federal Constituency',
//     desc: '360 Federal constituencies structured to reflect proportional population representation.',
//     icon: '🗳️',
//   },
//   {
//     title: 'LGA Chairman',
//     jurisdiction: 'Local Government Area (774 LGAs)',
//     desc: 'Grassroots municipal administration overseeing local developmental priorities.',
//     icon: '🏘️',
//   },
//   {
//     title: 'Ward Councillor',
//     jurisdiction: 'Electoral Ward',
//     desc: 'Community-level representation ensuring direct democratic voice per registered ward.',
//     icon: '📍',
//   },
// ];

// const SECURITY_PILLARS = [
//   {
//     title: 'Cryptographic Ballot Privacy',
//     desc: 'Ballots are decoupled from voter identity tokens immediately upon validation. Confirmation receipts prove ballot acceptance without storing or leaking selected candidates.',
//   },
//   {
//     title: 'Tamper-Evident Hash Chains',
//     desc: 'Every vote cast computes an immutable SHA-256 state hash linked to its predecessor. Any backdated database tampering breaks chain continuity instantly.',
//   },
//   {
//     title: 'Scoped Role Governance',
//     desc: 'Strict authorization controls ensure scoped administrators can only operate on designated offices and jurisdictions. Candidate approval requires Super Admin authorization.',
//   },
//   {
//     title: 'Anti-Enumeration Recovery',
//     desc: 'Password recovery flows return uniform identifiers regardless of account existence. A 24-hour mandatory cooling-off period prevents account takeover attacks.',
//   },
// ];

// export function LandingPage() {
//   const reduce = useReducedMotion();
//   const fade = (delay: number) =>
//     reduce
//       ? {}
//       : {
//           initial: { opacity: 0, y: 16 },
//           animate: { opacity: 1, y: 0 },
//           transition: { duration: 0.35, delay, ease: [0.22, 1, 0.36, 1] },
//         };

//   return (
//     <main id="main" className="font-sans text-text bg-background min-h-screen">
//       {/* Top Navbar */}
//       <nav className="border-b border-border bg-surface-raised sticky top-0 z-40">
//         <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between">
//           <div className="flex items-center gap-2">
//             <span className="text-xl font-bold text-primary tracking-tight">NigeriaVote</span>
//             <span className="text-xs bg-primary-subtle text-primary font-semibold px-2 py-0.5 rounded-pill">
//               Demo Simulation
//             </span>
//           </div>

//           <div className="flex items-center gap-3">
//             <Link to="/results" className="text-sm font-medium text-text-muted hover:text-text hidden sm:inline">
//               Live Results
//             </Link>
//             <Link to="/tally" className="text-sm font-medium text-text-muted hover:text-text hidden sm:inline">
//               Verify Tally
//             </Link>
//             <Link to="/lookup" className="text-sm font-medium text-text-muted hover:text-text hidden md:inline">
//               Voter Status
//             </Link>
//             <Link to="/login" className="no-underline">
//               <Button variant="secondary" className="text-sm py-1.5 px-3 min-h-[36px]">
//                 Sign In
//               </Button>
//             </Link>
//           </div>
//         </div>
//       </nav>

//       {/* Hero Section */}
//       <section className="max-w-6xl mx-auto px-4 pt-16 pb-14 md:pt-24 md:pb-20">
//         <motion.div {...fade(0)} className="max-w-3xl">
//           <div className="inline-flex items-center gap-2 px-3 py-1 rounded-pill bg-primary-subtle text-primary text-xs font-semibold uppercase tracking-wider mb-4">
//             <span>Portfolio Simulation</span>
//             <span>·</span>
//             <span>Non-INEC Demonstration</span>
//           </div>

//           <h1 className="text-4xl sm:text-5xl md:text-6xl font-extrabold text-text tracking-tight leading-tight">
//             Transparent, Verifiable Electoral Architecture
//           </h1>

//           <p className="mt-5 text-lg md:text-xl text-text-muted leading-relaxed">
//             A portfolio engineering simulation modelling the full Nigerian democratic structure:
//             hierarchical ballot presentation, zero-knowledge privacy guarantees, and an immutable,
//             tamper-evident hash chain for public tally verification.
//           </p>
//         </motion.div>

//         <motion.div {...fade(0.1)} className="mt-8">
//           <Disclaimer />
//         </motion.div>

//         <motion.div {...fade(0.2)} className="mt-10 flex flex-wrap gap-4">
//           <Link to="/login" className="no-underline">
//             <Button className="px-6 py-3 text-base">Sign In to Vote</Button>
//           </Link>
//           <Link to="/results" className="no-underline">
//             <Button variant="secondary" className="px-6 py-3 text-base">
//               View Live Results
//             </Button>
//           </Link>
//           <Link to="/tally" className="no-underline">
//             <Button variant="secondary" className="px-6 py-3 text-base">
//               Audit Tally Chain
//             </Button>
//           </Link>
//           <Link to="/admin/login" className="no-underline">
//             <Button variant="secondary" className="px-6 py-3 text-base">
//               Admin Portal
//             </Button>
//           </Link>
//         </motion.div>
//       </section>

//       {/* Electoral Hierarchy Section */}
//       <section className="bg-surface py-16 md:py-20 border-y border-border">
//         <div className="max-w-6xl mx-auto px-4">
//           <div className="max-w-2xl">
//             <p className="text-xs font-bold text-primary uppercase tracking-wider">Jurisdictional Coverage</p>
//             <h2 className="text-3xl font-bold text-text mt-1">Nigerian Electoral Structure</h2>
//             <p className="text-text-muted text-sm mt-2">
//               Ballots dynamically filter candidate options based on the voter's verified state, local government, and ward.
//             </p>
//           </div>

//           <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 mt-8">
//             {HIERARCHY_LEVELS.map((item, idx) => (
//               <motion.div
//                 key={item.title}
//                 {...fade(0.05 * idx)}
//                 className="card flex flex-col justify-between"
//               >
//                 <div>
//                   <div className="flex items-center justify-between">
//                     <span className="text-2xl">{item.icon}</span>
//                     <span className="text-xs font-semibold px-2 py-0.5 bg-surface text-text-muted rounded-sm border border-border">
//                       {item.jurisdiction}
//                     </span>
//                   </div>
//                   <h3 className="text-lg font-bold text-text mt-3">{item.title}</h3>
//                   <p className="text-text-muted text-sm mt-2">{item.desc}</p>
//                 </div>
//               </motion.div>
//             ))}
//           </div>
//         </div>
//       </section>

//       {/* Security & Integrity Architecture */}
//       <section className="py-16 md:py-20 max-w-6xl mx-auto px-4">
//         <div className="max-w-2xl">
//           <p className="text-xs font-bold text-primary uppercase tracking-wider">System Architecture</p>
//           <h2 className="text-3xl font-bold text-text mt-1">Electoral Integrity Pillars</h2>
//           <p className="text-text-muted text-sm mt-2">
//             Engineered with strict separation of powers, end-to-end verifiability, and privacy-preserving protocols.
//           </p>
//         </div>

//         <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mt-8">
//           {SECURITY_PILLARS.map((pillar) => (
//             <div key={pillar.title} className="card-lg flex flex-col justify-between">
//               <div>
//                 <h3 className="text-lg font-bold text-text">{pillar.title}</h3>
//                 <p className="text-text-muted text-sm mt-2 leading-relaxed">{pillar.desc}</p>
//               </div>
//             </div>
//           ))}
//         </div>
//       </section>

//       {/* Public Audit Callout Banner */}
//       <section className="bg-primary-subtle border-y border-border py-12">
//         <div className="max-w-6xl mx-auto px-4 flex flex-col md:flex-row items-center justify-between gap-6">
//           <div>
//             <h2 className="text-2xl font-bold text-primary">Verify Every Vote Block</h2>
//             <p className="text-sm text-text-muted max-w-xl mt-1">
//               Anyone can audit the SHA-256 hash-chain export without signing in. Confirm that no tally block was forged or modified after submission.
//             </p>
//           </div>
//           <Link to="/tally" className="no-underline">
//             <Button className="whitespace-nowrap px-6 py-3">Open Tally Verifier →</Button>
//           </Link>
//         </div>
//       </section>

//       {/* Footer */}
//       <footer className="max-w-6xl mx-auto px-4 py-12 flex flex-col gap-6">
//         <Disclaimer />
//         <div className="flex flex-col sm:flex-row items-center justify-between text-xs text-text-muted gap-4">
//           <p className="m-0">
//             {config.appName} · Educational & Engineering Portfolio Demo. Not affiliated with INEC.
//           </p>
//           <div className="flex gap-4">
//             <Link to="/lookup" className="text-primary hover:underline">Voter Lookup</Link>
//             <Link to="/results" className="text-primary hover:underline">Live Results</Link>
//             <Link to="/tally" className="text-primary hover:underline">Audit Chain</Link>
//             <a href={`mailto:${config.supportEmail}`} className="text-primary hover:underline">
//               {config.supportEmail}
//             </a>
//           </div>
//         </div>
//       </footer>
//     </main>
//   );
// }






import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { Disclaimer } from '../components/Disclaimer';
import { Button } from '../components/Button';

const HIERARCHY_LEVELS = [
  {
    title: 'Presidential',
    jurisdiction: 'National',
    desc: 'Federation-wide mandate requiring multi-state dispersion and national popular vote count.',
    icon: '🏛️',
  },
  {
    title: 'Gubernatorial',
    jurisdiction: 'State Level',
    desc: '36 States executive mandate with constitutionally defined local government spread.',
    icon: '🏢',
  },
  {
    title: 'Senatorial District',
    jurisdiction: 'District (3 per State + FCT)',
    desc: '109 Senatorial districts representing senatorial zones across the Nigerian federation.',
    icon: '⚖️',
  },
  {
    title: 'House of Representatives',
    jurisdiction: 'Federal Constituency',
    desc: '360 Federal constituencies structured to reflect proportional population representation.',
    icon: '🗳️',
  },
  {
    title: 'LGA Chairman',
    jurisdiction: 'Local Government Area (774 LGAs)',
    desc: 'Grassroots municipal administration overseeing local developmental priorities.',
    icon: '🏘️',
  },
  {
    title: 'Ward Councillor',
    jurisdiction: 'Electoral Ward',
    desc: 'Community-level representation ensuring direct democratic voice per registered ward.',
    icon: '📍',
  },
];

const SECURITY_PILLARS = [
  {
    title: 'Cryptographic Ballot Privacy',
    desc: 'Ballots are decoupled from voter identity tokens immediately upon validation. Confirmation receipts prove ballot acceptance without storing or leaking selected candidates.',
  },
  {
    title: 'Hardware Facial & Fingerprint Liveness',
    desc: 'Registration and ballot casting are restricted to the mobile application, requiring real-time facial liveness and biometric validation directly from device Secure Enclave hardware.',
  },
  {
    title: 'Tamper-Evident Hash Chains',
    desc: 'Every vote cast computes an immutable SHA-256 state hash linked to its predecessor. Any database tampering breaks chain continuity instantly.',
  },
  {
    title: 'Single-Device Enforced Integrity',
    desc: 'Accounts are restricted to a single authenticated device session. Any concurrent access terminates unauthorized voting attempts immediately.',
  },
];

export function LandingPage() {
  const reduce = useReducedMotion();
  const fade = (delay: number) =>
    reduce
      ? {}
      : {
          initial: { opacity: 0, y: 16 },
          animate: { opacity: 1, y: 0 },
          transition: { duration: 0.35, delay, ease: [0.22, 1, 0.36, 1] },
        };

  return (
    <main id="main" className="font-sans text-text dark:text-gray-100 bg-background dark:bg-surface-dark min-h-[calc(100vh-64px)] transition-colors duration-200">
      {/* Top Notice Banner */}
      <div className="bg-primary-subtle dark:bg-primary-darkSubtle text-primary dark:text-emerald-300 border-b border-border dark:border-surface-borderDark text-xs py-2.5 px-4 text-center font-medium transition-colors">
        🗳️ Voter registration and ballot casting require the <strong>Mobile App</strong> for hardware facial liveness and fingerprint verification.
      </div>

      {/* Hero Section */}
      <section className="max-w-6xl mx-auto px-4 pt-12 pb-14 md:pt-16 md:pb-20">
        <motion.div {...fade(0)} className="max-w-3xl">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-pill bg-primary-subtle dark:bg-primary-darkSubtle text-primary dark:text-emerald-300 text-xs font-semibold uppercase tracking-wider mb-4 border border-emerald-200 dark:border-emerald-800">
            <span>Engineering Simulation</span>
            <span>·</span>
            <span>Non-INEC Portfolio Demo</span>
          </div>

          <h1 className="text-4xl sm:text-5xl md:text-6xl font-extrabold text-text dark:text-white tracking-tight leading-tight">
            Transparent, Biometrically-Secured Electoral Platform
          </h1>

          <p className="mt-5 text-lg md:text-xl text-text-muted dark:text-gray-300 leading-relaxed">
            A secure electoral architecture simulating the full Nigerian democratic hierarchy:
            hardware-backed facial liveness, single-device session locking, and an immutable public SHA-256 hash-chain tally.
          </p>
        </motion.div>

        <motion.div {...fade(0.1)} className="mt-8">
          <Disclaimer />
        </motion.div>

        <motion.div {...fade(0.2)} className="mt-10 flex flex-wrap gap-4">
          <Link to="/register" className="no-underline">
            <Button className="px-6 py-3 text-base">Get Mobile App to Vote 📱</Button>
          </Link>
          <Link to="/results" className="no-underline">
            <Button variant="secondary" className="px-6 py-3 text-base">
              View Live Results
            </Button>
          </Link>
          <Link to="/tally" className="no-underline">
            <Button variant="secondary" className="px-6 py-3 text-base">
              Audit Tally Chain
            </Button>
          </Link>
          <Link to="/lookup" className="no-underline">
            <Button variant="secondary" className="px-6 py-3 text-base">
              Voter Status
            </Button>
          </Link>
          <Link to="/admin/login" className="no-underline">
            <Button variant="secondary" className="px-6 py-3 text-base">
              Admin Portal
            </Button>
          </Link>
        </motion.div>
      </section>

      {/* Electoral Hierarchy Section */}
      <section className="bg-surface dark:bg-surface-raisedDark/40 py-16 md:py-20 border-y border-border dark:border-surface-borderDark transition-colors">
        <div className="max-w-6xl mx-auto px-4">
          <div className="max-w-2xl">
            <p className="text-xs font-bold text-primary dark:text-emerald-400 uppercase tracking-wider">
              Jurisdictional Coverage
            </p>
            <h2 className="text-3xl font-bold text-text dark:text-white mt-1">
              Nigerian Democratic Structure
            </h2>
            <p className="text-text-muted dark:text-gray-300 text-sm mt-2">
              Ballots dynamically filter candidate options based on the voter's verified state, local government, and ward.
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 mt-8">
            {HIERARCHY_LEVELS.map((item, idx) => (
              <motion.div
                key={item.title}
                {...fade(0.05 * idx)}
                className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between"
              >
                <div>
                  <div className="flex items-center justify-between">
                    <span className="text-2xl">{item.icon}</span>
                    <span className="text-xs font-semibold px-2 py-0.5 bg-surface dark:bg-surface-dark text-text-muted dark:text-gray-300 rounded-sm border border-border dark:border-surface-borderDark">
                      {item.jurisdiction}
                    </span>
                  </div>
                  <h3 className="text-lg font-bold text-text dark:text-white mt-3">{item.title}</h3>
                  <p className="text-text-muted dark:text-gray-300 text-sm mt-2">{item.desc}</p>
                </div>
              </motion.div>
            ))}
          </div>
        </div>
      </section>

      {/* Security & Integrity Architecture */}
      <section className="py-16 md:py-20 max-w-6xl mx-auto px-4">
        <div className="max-w-2xl">
          <p className="text-xs font-bold text-primary dark:text-emerald-400 uppercase tracking-wider">
            Security Architecture
          </p>
          <h2 className="text-3xl font-bold text-text dark:text-white mt-1">
            Four Pillars of Electoral Integrity
          </h2>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mt-8">
          {SECURITY_PILLARS.map((pillar) => (
            <div
              key={pillar.title}
              className="card-lg dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between"
            >
              <div>
                <h3 className="text-lg font-bold text-text dark:text-white">{pillar.title}</h3>
                <p className="text-text-muted dark:text-gray-300 text-sm mt-2 leading-relaxed">{pillar.desc}</p>
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* Public Audit Callout Banner */}
      <section className="bg-primary-subtle dark:bg-primary-darkSubtle border-y border-border dark:border-surface-borderDark py-12 transition-colors">
        <div className="max-w-6xl mx-auto px-4 flex flex-col md:flex-row items-center justify-between gap-6">
          <div>
            <h2 className="text-2xl font-bold text-primary dark:text-emerald-400">
              Verify Every Vote Block
            </h2>
            <p className="text-sm text-text-muted dark:text-gray-300 max-w-xl mt-1">
              Anyone can audit the SHA-256 hash-chain export without signing in. Confirm that no tally block was forged or modified after submission.
            </p>
          </div>
          <Link to="/tally" className="no-underline">
            <Button className="whitespace-nowrap px-6 py-3">Open Tally Verifier →</Button>
          </Link>
        </div>
      </section>
    </main>
  );
}
