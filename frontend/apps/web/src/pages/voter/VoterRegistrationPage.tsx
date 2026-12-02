// import { useState, useRef, type FormEvent } from 'react';
// import { Link, useNavigate } from 'react-router-dom';
// import { motion, useReducedMotion } from 'framer-motion';
// import { identityApi } from '../../api/identityApi';
// import { normalizeApiError } from '../../api/client';
// import { NIGERIAN_STATES } from '../../constants/nigerianStates';
// import { Button } from '../../components/Button';
// import { TextInput } from '../../components/TextInput';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
//
// export function VoterRegistrationPage() {
//   const reduce = useReducedMotion();
//   const navigate = useNavigate();
//
//   const [fullName, setFullName] = useState('');
//   const [dateOfBirth, setDateOfBirth] = useState('');
//   const [stateOfOrigin, setStateOfOrigin] = useState('');
//   const [lgaOfOrigin, setLgaOfOrigin] = useState('');
//   const [stateOfResidence, setStateOfResidence] = useState('');
//   const [email, setEmail] = useState('');
//   const [selfieData, setSelfieData] = useState<string | null>(null);
//
//   const [cameraActive, setCameraActive] = useState(false);
//   const [submitting, setSubmitting] = useState(false);
//   const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
//   const [formError, setFormError] = useState<string | null>(null);
//
//   const videoRef = useRef<HTMLVideoElement | null>(null);
//
//   // Validate 18+ requirement
//   function checkAge(dobString: string): boolean {
//     if (!dobString) return false;
//     const dob = new Date(dobString);
//     const today = new Date();
//     let age = today.getFullYear() - dob.getFullYear();
//     const monthDiff = today.getMonth() - dob.getMonth();
//     if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < dob.getDate())) {
//       age--;
//     }
//     return age >= 18;
//   }
//
//   // Camera capture
//   async function startCamera() {
//     setCameraActive(true);
//     try {
//       const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' } });
//       if (videoRef.current) {
//         videoRef.current.srcObject = stream;
//       }
//     } catch {
//       setCameraActive(false);
//       setFormError('Camera access was denied. You can continue with an automated project identity selfie.');
//     }
//   }
//
//   function capturePhoto() {
//     if (!videoRef.current) return;
//     const video = videoRef.current;
//     const canvas = document.createElement('canvas');
//     canvas.width = video.videoWidth || 320;
//     canvas.height = video.videoHeight || 240;
//     const ctx = canvas.getContext('2d');
//     if (ctx) {
//       ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
//       setSelfieData(canvas.toDataURL('image/jpeg', 0.8));
//     }
//     // Stop stream
//     const stream = video.srcObject as MediaStream | null;
//     stream?.getTracks().forEach((track) => track.stop());
//     setCameraActive(false);
//   }
//
//   function validate(): boolean {
//     const errs: Record<string, string> = {};
//     if (!fullName.trim()) errs.fullName = 'Full legal name is required.';
//     if (!dateOfBirth) {
//       errs.dateOfBirth = 'Date of birth is required.';
//     } else if (!checkAge(dateOfBirth)) {
//       errs.dateOfBirth = 'You must be at least 18 years old to register to vote.';
//     }
//     if (!stateOfOrigin) errs.stateOfOrigin = 'Select your State of Origin.';
//     if (!lgaOfOrigin.trim()) errs.lgaOfOrigin = 'LGA of Origin is required.';
//     if (!stateOfResidence) errs.stateOfResidence = 'Select your State of Residence.';
//     if (!email.trim() || !email.includes('@')) errs.email = 'A valid email address is required.';
//     setFieldErrors(errs);
//     return Object.keys(errs).length === 0;
//   }
//
//   async function onSubmit(e: FormEvent) {
//     e.preventDefault();
//     if (submitting) return;
//     setFormError(null);
//     if (!validate()) return;
//
//     setSubmitting(true);
//     try {
//       // In this demo, if no live webcam capture was made, we send an application-generated selfie reference
//       const finalSelfie = selfieData
//         ? `data:image/jpeg;base64,${selfieData.split(',')[1]?.slice(0, 40)}...`
//         : `demo-selfie-ref://${crypto.randomUUID()}`;
//
//       const res = await identityApi.register({
//         fullName: fullName.trim(),
//         dateOfBirth,
//         stateOfOrigin,
//         lgaOfOrigin: lgaOfOrigin.trim(),
//         stateOfResidence,
//         email: email.trim(),
//         selfieRef: finalSelfie,
//       });
//
//       // Advance to email OTP verification
//       navigate(
//         `/identity/verify-email?ain=${encodeURIComponent(res.appIdentityNumber)}&id=${encodeURIComponent(res.id)}&email=${encodeURIComponent(email.trim())}`,
//         { replace: true }
//       );
//     } catch (err) {
//       const norm = normalizeApiError(err);
//       if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
//       setFormError(norm.message);
//     } finally {
//       setSubmitting(false);
//     }
//   }
//
//   return (
//     <motion.main
//       id="main"
//       initial={reduce ? false : { opacity: 0, y: 8 }}
//       animate={{ opacity: 1, y: 0 }}
//       transition={{ duration: 0.25 }}
//       style={shellStyle}
//     >
//       <header style={{ marginBottom: spacing[4] }}>
//         <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
//           Voter Identity Registration
//         </p>
//         <h1 style={h1Style}>Apply for an App Identity Number</h1>
//         <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
//           Register your electoral details to receive an App Identity Number (AIN). This identifier is project-issued and not an official Nigerian NIN.
//         </p>
//       </header>
//
//       <Disclaimer compact />
//
//       <form onSubmit={onSubmit} noValidate style={{ marginTop: spacing[5], display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
//         <TextInput
//           label="Full Legal Name"
//           name="fullName"
//           value={fullName}
//           onChange={(e) => setFullName(e.target.value)}
//           placeholder="e.g. Chukwuma Adaeze Bello"
//           error={fieldErrors.fullName}
//           disabled={submitting}
//           required
//         />
//
//         <TextInput
//           label="Date of Birth"
//           name="dateOfBirth"
//           type="date"
//           value={dateOfBirth}
//           onChange={(e) => setDateOfBirth(e.target.value)}
//           hint="Must be at least 18 years old to vote."
//           error={fieldErrors.dateOfBirth}
//           disabled={submitting}
//           required
//         />
//
//         <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: spacing[3] }}>
//           <div>
//             <label htmlFor="state-origin" style={labelStyle}>State of Origin</label>
//             <select
//               id="state-origin"
//               value={stateOfOrigin}
//               onChange={(e) => setStateOfOrigin(e.target.value)}
//               style={selectStyle}
//               disabled={submitting}
//             >
//               <option value="">Select State…</option>
//               {NIGERIAN_STATES.map((s) => (
//                 <option key={s.value} value={s.value}>{s.label}</option>
//               ))}
//             </select>
//             {fieldErrors.stateOfOrigin && <p style={errorStyle}>{fieldErrors.stateOfOrigin}</p>}
//           </div>
//
//           <TextInput
//             label="LGA of Origin"
//             name="lgaOfOrigin"
//             value={lgaOfOrigin}
//             onChange={(e) => setLgaOfOrigin(e.target.value)}
//             placeholder="e.g. Ikeja"
//             error={fieldErrors.lgaOfOrigin}
//             disabled={submitting}
//             required
//           />
//         </div>
//
//         <div>
//           <label htmlFor="state-residence" style={labelStyle}>State of Residence (Voting State)</label>
//           <select
//             id="state-residence"
//             value={stateOfResidence}
//             onChange={(e) => setStateOfResidence(e.target.value)}
//             style={selectStyle}
//             disabled={submitting}
//           >
//             <option value="">Select State of Residence…</option>
//             {NIGERIAN_STATES.map((s) => (
//               <option key={s.value} value={s.value}>{s.label}</option>
//             ))}
//           </select>
//           {fieldErrors.stateOfResidence && <p style={errorStyle}>{fieldErrors.stateOfResidence}</p>}
//         </div>
//
//         <TextInput
//           label="Email Address"
//           name="email"
//           type="email"
//           autoComplete="email"
//           value={email}
//           onChange={(e) => setEmail(e.target.value)}
//           hint="We will email your verification code and Voter ID to this address."
//           error={fieldErrors.email}
//           disabled={submitting}
//           required
//         />
//
//         {/* Live Selfie Section */}
//         <div style={{ border: `1px solid ${colors.border}`, borderRadius: radius.md, padding: spacing[4], background: colors.surfaceRaised }}>
//           <label style={labelStyle}>Identity Selfie Verification</label>
//           <p style={{ margin: `0 0 ${spacing[2]}px`, fontSize: typography.size.xs, color: colors.textMuted }}>
//             Used for support operator human verification. You can take a live photo or use our simulated identity photo reference.
//           </p>
//
//           {cameraActive ? (
//             <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[2], alignItems: 'center' }}>
//               <video ref={videoRef} autoPlay playsInline style={{ width: '100%', maxWidth: 320, borderRadius: radius.md }} />
//               <Button type="button" onClick={capturePhoto}>Take Snapshot</Button>
//             </div>
//           ) : selfieData ? (
//             <div style={{ display: 'flex', alignItems: 'center', gap: spacing[3] }}>
//               <img src={selfieData} alt="Captured Selfie" style={{ width: 80, height: 80, objectFit: 'cover', borderRadius: radius.md }} />
//               <div>
//                 <p style={{ margin: 0, fontSize: typography.size.sm, fontWeight: 600, color: colors.success }}>✓ Photo Captured</p>
//                 <button
//                   type="button"
//                   onClick={startCamera}
//                   style={{ background: 'transparent', border: 'none', color: colors.primary, cursor: 'pointer', fontSize: typography.size.xs, textDecoration: 'underline', padding: 0, marginTop: 4 }}
//                 >
//                   Retake photo
//                 </button>
//               </div>
//             </div>
//           ) : (
//             <Button type="button" variant="secondary" onClick={startCamera}>
//               📷 Open Camera & Take Selfie
//             </Button>
//           )}
//         </div>
//
//         {formError && (
//           <div role="alert" style={{ background: colors.dangerSubtle, color: colors.danger, border: `1px solid ${colors.danger}`, padding: spacing[3], borderRadius: radius.md, fontSize: typography.size.sm }}>
//             {formError}
//           </div>
//         )}
//
//         <Button type="submit" loading={submitting} fullWidth>
//           {submitting ? 'Registering…' : 'Submit Identity Application'}
//         </Button>
//       </form>
//
//       <footer style={{ marginTop: spacing[6], textAlign: 'center', fontSize: typography.size.sm, color: colors.textMuted }}>
//         Already have your Voter ID? <Link to="/login" style={{ color: colors.primary, fontWeight: 600 }}>Sign in</Link>
//       </footer>
//     </motion.main>
//   );
// }
//
// const shellStyle: React.CSSProperties = { maxWidth: 640, margin: '0 auto', padding: spacing[6], fontFamily: typography.fontFamily.regular, color: colors.text };
// const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };
// const labelStyle: React.CSSProperties = { display: 'block', fontSize: typography.size.sm, fontWeight: 500, color: colors.text, marginBottom: 4 };
// const selectStyle: React.CSSProperties = { width: '100%', minHeight: 44, padding: `${spacing[2]}px ${spacing[3]}px`, borderRadius: radius.md, border: `1px solid ${colors.border}`, background: colors.surfaceRaised, color: colors.text, fontSize: typography.size.md };
// const errorStyle: React.CSSProperties = { margin: '4px 0 0', color: colors.danger, fontSize: typography.size.xs };


import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { Disclaimer } from '../../components/Disclaimer';
import { InstallBanner } from '../../components/InstallBanner';
import { colors, spacing, typography } from '../../theme';

export function VoterRegistrationPage() {
  const reduce = useReducedMotion();

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
          Voter Identity Registration
        </p>
        <h1 style={{ margin: 0, fontSize: typography.size['2xl'] }}>
          Apply for an App Identity Number
        </h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          Registration happens inside the mobile app so we can capture your identity selfie and secure your device.
          The AIN you receive is project-issued and not an official Nigerian NIN.
        </p>
      </header>

      <Disclaimer compact />

      <InstallBanner />

      <footer style={{ marginTop: spacing[6], textAlign: 'center', fontSize: typography.size.sm, color: colors.textMuted }}>
        Already have your Voter ID? <Link to="/login" style={{ color: colors.primary, fontWeight: 600 }}>Sign in</Link>
      </footer>
    </motion.main>
  );
}

const shellStyle: React.CSSProperties = {
  maxWidth: 640,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};