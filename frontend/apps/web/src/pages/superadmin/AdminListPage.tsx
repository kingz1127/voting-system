// import { useState, type FormEvent } from 'react';
// import { createPortal } from 'react-dom';
// import { Link } from 'react-router-dom';
// import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
// import { motion, useReducedMotion } from 'framer-motion';
// import { adminUsersApi, type AdminUser, type InviteAdminResponse } from '../../api/adminUsersApi';
// import { adminApi } from '../../api/adminApi';
// import { electionApi } from '../../api/electionApi';
// import { normalizeApiError } from '../../api/client';
// import { useAuthStore } from '../../store/authStore';
// import { NIGERIAN_STATES } from '../../constants/nigerianStates';
// import { Button } from '../../components/Button';
// import { TextInput } from '../../components/TextInput';
// import { Disclaimer } from '../../components/Disclaimer';

// // Extended jurisdictions including Federal/National
// const JURISDICTIONS = [
//   { value: 'NATIONAL', label: 'National (Federal / Presidential)' },
//   ...NIGERIAN_STATES,
// ];

// export function AdminListPage() {
//   const reduce = useReducedMotion();
//   const user = useAuthStore((s) => s.user);
//   const qc = useQueryClient();

//   // Invite modal state
//   const [showInviteModal, setShowInviteModal] = useState(false);
//   const [email, setEmail] = useState('');
//   const [scopeType, setScopeType] = useState<'OFFICE' | 'JURISDICTION'>('JURISDICTION');
//   const [selectedCycleId, setSelectedCycleId] = useState('');
//   const [selectedOfficeId, setSelectedOfficeId] = useState('');
//   const [jurisdictionState, setJurisdictionState] = useState('');
//   const [jurisdictionLga, setJurisdictionLga] = useState('');
//   const [notes, setNotes] = useState('');
//   const [inviteError, setInviteError] = useState<string | null>(null);
//   const [inviteSuccess, setInviteSuccess] = useState<InviteAdminResponse | null>(null);

//   // Add scope modal state
//   const [scopeModalUser, setScopeModalUser] = useState<AdminUser | null>(null);
//   const [extraScopeType, setExtraScopeType] = useState<'OFFICE' | 'JURISDICTION'>('JURISDICTION');
//   const [extraCycleId, setExtraCycleId] = useState('');
//   const [extraOfficeId, setExtraOfficeId] = useState('');
//   const [extraJurisdictionState, setExtraJurisdictionState] = useState('');
//   const [extraJurisdictionLga, setExtraJurisdictionLga] = useState('');
//   const [extraScopeNotes, setExtraScopeNotes] = useState('');
//   const [scopeError, setScopeError] = useState<string | null>(null);

//   // Load admins
//   const usersQuery = useQuery({
//     queryKey: ['admin', 'users'],
//     queryFn: () => adminUsersApi.list(),
//     staleTime: 15_000,
//   });

//   // Load election cycles
//   const cyclesQuery = useQuery({
//     queryKey: ['admin-list', 'cycles'],
//     queryFn: () => electionApi.listCycles(),
//     staleTime: 30_000,
//   });

//   const availableCycles = cyclesQuery.data?.filter((c) => c.status !== 'CLOSED') ?? [];
//   const defaultCycleId = availableCycles[0]?.id ?? '';

//   const effectiveInviteCycleId = selectedCycleId || defaultCycleId;
//   const effectiveExtraCycleId = extraCycleId || defaultCycleId;

//   // Load offices
//   const allOfficesQuery = useQuery({
//     queryKey: ['offices', 'all-for-mapping', effectiveInviteCycleId],
//     queryFn: () => electionApi.listOffices({ electionCycleId: effectiveInviteCycleId }),
//     enabled: !!effectiveInviteCycleId,
//     staleTime: 30_000,
//   });

//   const extraOfficesQuery = useQuery({
//     queryKey: ['offices', 'all-for-extra', effectiveExtraCycleId],
//     queryFn: () => electionApi.listOffices({ electionCycleId: effectiveExtraCycleId }),
//     enabled: !!effectiveExtraCycleId,
//     staleTime: 30_000,
//   });

//   // Clean human-readable scope label helper (Zero UUIDs)
//   function formatScopeDisplay(scopeType: string, scopeValue: string): string {
//     if (scopeType === 'OFFICE') {
//       const office =
//         allOfficesQuery.data?.find((o) => o.id === scopeValue) ||
//         extraOfficesQuery.data?.find((o) => o.id === scopeValue);
//       if (office) {
//         return `${office.type} — ${office.jurisdictionValue} (${office.jurisdictionLevel})`;
//       }
//       return 'Electoral Office Scope';
//     }

//     if (scopeType === 'JURISDICTION') {
//       if (scopeValue === 'NATIONAL') return 'National (Federation-Wide Mandate)';
//       if (scopeValue.includes(':')) {
//         const [state, lga] = scopeValue.split(':');
//         return `${state} State (${lga} LGA)`;
//       }
//       return `${scopeValue} State (Full State Scope)`;
//     }

//     return scopeValue;
//   }

//   // Mutations
//   const inviteMutation = useMutation({
//     mutationFn: (payload: { email: string; scopeType: 'OFFICE' | 'JURISDICTION'; scopeValue: string; notes?: string }) =>
//       adminUsersApi.invite(payload),
//     onSuccess: (data) => {
//       setInviteSuccess(data);
//       setInviteError(null);
//       setEmail('');
//       setSelectedOfficeId('');
//       setJurisdictionState('');
//       setJurisdictionLga('');
//       setNotes('');
//       qc.invalidateQueries({ queryKey: ['admin', 'users'] });
//     },
//     onError: (err) => setInviteError(normalizeApiError(err).message),
//   });

//   const suspendMutation = useMutation({
//     mutationFn: (userId: string) => adminUsersApi.suspend(userId),
//     onSuccess: () => qc.invalidateQueries({ queryKey: ['admin', 'users'] }),
//   });

//   const reactivateMutation = useMutation({
//     mutationFn: (userId: string) => adminUsersApi.reactivate(userId),
//     onSuccess: () => qc.invalidateQueries({ queryKey: ['admin', 'users'] }),
//   });

//   const revokeScopeMutation = useMutation({
//     mutationFn: (assignmentId: string) => adminApi.deleteAssignment(assignmentId),
//     onSuccess: () => {
//       qc.invalidateQueries({ queryKey: ['admin', 'users'] });
//     },
//     onError: (err) => {
//       alert(`Failed to revoke scope: ${normalizeApiError(err).message}`);
//     },
//   });

//   const addScopeMutation = useMutation({
//     mutationFn: (payload: { adminId: string; adminLoginId: string; scopeType: 'OFFICE' | 'JURISDICTION'; scopeValue: string; notes?: string }) =>
//       adminApi.createAssignment(payload),
//     onSuccess: () => {
//       qc.invalidateQueries({ queryKey: ['admin', 'users'] });
//       setScopeModalUser(null);
//       setExtraOfficeId('');
//       setExtraJurisdictionState('');
//       setExtraJurisdictionLga('');
//       setExtraScopeNotes('');
//       setScopeError(null);
//     },
//     onError: (err) => setScopeError(normalizeApiError(err).message),
//   });

//   function onInviteSubmit(e: FormEvent) {
//     e.preventDefault();
//     setInviteError(null);
//     if (!email.trim()) {
//       setInviteError('Email address is required.');
//       return;
//     }
//     if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
//       setInviteError('Please enter a valid email address (e.g. admin@voting.ng).');
//       return;
//     }

//     let finalScopeValue = '';
//     if (scopeType === 'OFFICE') {
//       if (!selectedOfficeId) {
//         setInviteError('Please select an office.');
//         return;
//       }
//       finalScopeValue = selectedOfficeId;
//     } else {
//       if (!jurisdictionState) {
//         setInviteError('Please select a jurisdiction.');
//         return;
//       }
//       finalScopeValue =
//         jurisdictionState === 'NATIONAL'
//           ? 'NATIONAL'
//           : jurisdictionLga.trim()
//           ? `${jurisdictionState}:${jurisdictionLga.trim().toUpperCase()}`
//           : jurisdictionState;
//     }

//     inviteMutation.mutate({
//       email: email.trim(),
//       scopeType,
//       scopeValue: finalScopeValue,
//       notes: notes.trim() || undefined,
//     });
//   }

//   function onAddScopeSubmit(e: FormEvent) {
//     e.preventDefault();
//     if (!scopeModalUser) return;
//     setScopeError(null);

//     let finalScopeValue = '';
//     if (extraScopeType === 'OFFICE') {
//       if (!extraOfficeId) {
//         setScopeError('Please select an office.');
//         return;
//       }
//       finalScopeValue = extraOfficeId;
//     } else {
//       if (!extraJurisdictionState) {
//         setScopeError('Please select a jurisdiction.');
//         return;
//       }
//       finalScopeValue =
//         extraJurisdictionState === 'NATIONAL'
//           ? 'NATIONAL'
//           : extraJurisdictionLga.trim()
//           ? `${extraJurisdictionState}:${extraJurisdictionLga.trim().toUpperCase()}`
//           : extraJurisdictionState;
//     }

//     addScopeMutation.mutate({
//       adminId: scopeModalUser.userId,
//       adminLoginId: scopeModalUser.loginId,
//       scopeType: extraScopeType,
//       scopeValue: finalScopeValue,
//       notes: extraScopeNotes.trim() || undefined,
//     });
//   }

//   if (!user || user.role !== 'SUPER_ADMIN') {
//     return (
//       <div className="p-6 text-center">
//         <h1 className="text-xl font-bold">Access denied</h1>
//         <p className="text-text-muted mt-1">Super Administrator privileges required.</p>
//         <Link to="/" className="text-primary mt-2 inline-block">← Home</Link>
//       </div>
//     );
//   }

//   return (
//     <motion.div
//       initial={reduce ? false : { opacity: 0, y: 8 }}
//       animate={{ opacity: 1, y: 0 }}
//       transition={{ duration: 0.25 }}
//       className="max-w-6xl mx-auto space-y-6"
//     >
//       <header className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
//         <div>
//           <p className="text-xs uppercase font-bold text-primary tracking-wider">
//             Super Admin Control Center
//           </p>
//           <h1 className="text-3xl font-extrabold text-text dark:text-white tracking-tight mt-1">
//             Administrator Accounts & Scopes
//           </h1>
//           <p className="text-sm text-text-muted dark:text-gray-400 mt-1">
//             Manage authorized scoped admins. Admins can only register candidates and review voters within their assigned race or jurisdiction.
//           </p>
//         </div>
//         <Button
//           onClick={() => {
//             setShowInviteModal(true);
//             setInviteSuccess(null);
//             setInviteError(null);
//           }}
//           className="whitespace-nowrap"
//         >
//           + Invite New Admin
//         </Button>
//       </header>

//       <Disclaimer compact />

//       {/* Admin User Cards */}
//       <section className="space-y-4">
//         {usersQuery.isPending ? (
//           <p className="text-text-muted dark:text-gray-400">Loading administrators…</p>
//         ) : usersQuery.isError ? (
//           <div role="alert" className="p-4 rounded-md bg-danger-subtle border border-danger text-danger text-sm">
//             {normalizeApiError(usersQuery.error).message}
//           </div>
//         ) : !usersQuery.data?.length ? (
//           <div className="card text-center p-8 text-text-muted dark:text-gray-400">
//             No administrator accounts found. Click <strong>+ Invite New Admin</strong> above.
//           </div>
//         ) : (
//           usersQuery.data.map((admin) => (
//             <div
//               key={admin.userId}
//               className="card dark:bg-surface-raisedDark dark:border-surface-borderDark space-y-4"
//             >
//               <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-3">
//                 <div>
//                   <div className="flex items-center gap-2 flex-wrap">
//                     <strong className="text-base text-text dark:text-white">{admin.email}</strong>
//                     <span
//                       className={`text-xs px-2.5 py-0.5 rounded-full font-bold ${
//                         admin.status === 'ACTIVE'
//                           ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300'
//                           : admin.status === 'SUSPENDED'
//                           ? 'bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-300'
//                           : 'bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300'
//                       }`}
//                     >
//                       {admin.status}
//                     </span>
//                     {admin.firstLoginCompleted ? (
//                       <span className="text-xs text-text-muted dark:text-gray-400">· Active Session</span>
//                     ) : (
//                       <span className="text-xs text-amber-600 dark:text-amber-400 font-semibold">· First Login Pending</span>
//                     )}
//                   </div>
//                   <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
//                     Authorized Username: <strong className="text-text dark:text-gray-200">{admin.loginId}</strong>
//                   </p>
//                 </div>

//                 <div className="flex items-center gap-2">
//                   <Button
//                     variant="secondary"
//                     className="text-xs py-1.5 px-3 min-h-[36px]"
//                     onClick={() => {
//                       setScopeModalUser(admin);
//                       setScopeError(null);
//                     }}
//                   >
//                     + Assign Scope
//                   </Button>

//                   {admin.status !== 'ACTIVE' ? (
//                     <Button
//                       variant="primary"
//                       className="text-xs py-1.5 px-3 min-h-[36px]"
//                       onClick={() => reactivateMutation.mutate(admin.userId)}
//                       loading={reactivateMutation.isPending && reactivateMutation.variables === admin.userId}
//                     >
//                       Activate Account
//                     </Button>
//                   ) : (
//                     <Button
//                       variant="danger"
//                       className="text-xs py-1.5 px-3 min-h-[36px]"
//                       onClick={() => suspendMutation.mutate(admin.userId)}
//                       loading={suspendMutation.isPending && suspendMutation.variables === admin.userId}
//                     >
//                       Suspend
//                     </Button>
//                   )}
//                 </div>
//               </div>

//               {/* Clean Human-Readable Scopes */}
//               <div className="border-t border-border dark:border-surface-borderDark pt-3">
//                 <span className="text-xs font-bold uppercase tracking-wider text-text-muted dark:text-gray-400">
//                   Authorized Scopes ({admin.activeScopes?.length ?? 0})
//                 </span>

//                 {!admin.activeScopes?.length ? (
//                   <p className="text-xs text-amber-600 dark:text-amber-400 mt-1">
//                     No active scope. Admin cannot register candidates or review voters until assigned.
//                   </p>
//                 ) : (
//                   <ul className="mt-2 space-y-1.5 list-none p-0">
//                     {admin.activeScopes.map((scope) => (
//                       <li
//                         key={scope.assignmentId}
//                         className="p-3 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark flex justify-between items-center text-xs"
//                       >
//                         <div>
//                           <span className="font-bold text-primary mr-2 uppercase tracking-wide">
//                             {scope.scopeType}:
//                           </span>
//                           <span className="font-semibold text-text dark:text-white">
//                             {formatScopeDisplay(scope.scopeType, scope.scopeValue)}
//                           </span>
//                           {scope.notes && (
//                             <span className="text-text-muted dark:text-gray-400 block mt-0.5">
//                               Note: {scope.notes}
//                             </span>
//                           )}
//                         </div>
//                         <button
//                           type="button"
//                           onClick={() => revokeScopeMutation.mutate(scope.assignmentId)}
//                           disabled={revokeScopeMutation.isPending}
//                           className="text-danger hover:underline font-semibold ml-3"
//                         >
//                           Revoke
//                         </button>
//                       </li>
//                     ))}
//                   </ul>
//                 )}
//               </div>
//             </div>
//           ))
//         )}
//       </section>

//       {/* ── Invite Modal (portaled to body) ── */}
//       {showInviteModal &&
//         createPortal(
//           <div
//             className="fixed inset-0 z-50 overflow-y-auto"
//             onClick={() => setShowInviteModal(false)}
//           >
//             <div className="min-h-[100dvh] bg-black/60 backdrop-blur-sm flex items-start justify-center p-4 py-6">
//               <div
//                 className="w-full max-w-lg bg-white dark:bg-surface-raisedDark rounded-xl p-6 sm:p-8 shadow-2xl space-y-4 border border-border dark:border-surface-borderDark"
//                 onClick={(e) => e.stopPropagation()}
//               >
//                 <div>
//                   <h2 className="text-2xl font-extrabold text-text dark:text-white">Invite Administrator</h2>
//                   <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
//                     Creates an account and sends a temporary password with initial scope permissions.
//                   </p>
//                 </div>

//                 {inviteSuccess ? (
//                   <div className="space-y-4">
//                     <div className="p-4 rounded-md bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-500 text-emerald-900 dark:text-emerald-200 text-sm space-y-2">
//                       <p className="font-bold">✓ Administrator Created Successfully</p>
//                       <p className="text-xs">{inviteSuccess.message}</p>
//                       <p className="text-xs">
//                         Temporary Password Expiration:{' '}
//                         <strong>{new Date(inviteSuccess.tempPasswordExpiresAt).toLocaleString()}</strong>
//                       </p>
//                     </div>
//                     <Button onClick={() => setShowInviteModal(false)} fullWidth>
//                       Close
//                     </Button>
//                   </div>
//                 ) : (
//                   <form onSubmit={onInviteSubmit} noValidate className="space-y-4">
//                     <TextInput
//                       label="Administrator Email Address"
//                       type="email"
//                       value={email}
//                       onChange={(e) => setEmail(e.target.value)}
//                       placeholder="admin@voting.ng"
//                       required
//                     />

//                     <div>
//                       <label className="label">Assignment Scope Type</label>
//                       <div className="grid grid-cols-2 gap-2 mt-1">
//                         <button
//                           type="button"
//                           onClick={() => setScopeType('JURISDICTION')}
//                           className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
//                             scopeType === 'JURISDICTION'
//                               ? 'bg-primary text-white border-primary shadow-sm'
//                               : 'border-border dark:border-surface-borderDark text-text-muted hover:bg-gray-50 dark:hover:bg-gray-800'
//                           }`}
//                         >
//                           Jurisdiction (Recommended)
//                         </button>
//                         <button
//                           type="button"
//                           onClick={() => setScopeType('OFFICE')}
//                           className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
//                             scopeType === 'OFFICE'
//                               ? 'bg-primary text-white border-primary shadow-sm'
//                               : 'border-border dark:border-surface-borderDark text-text-muted hover:bg-gray-50 dark:hover:bg-gray-800'
//                           }`}
//                         >
//                           Specific Office Race
//                         </button>
//                       </div>
//                     </div>

//                     {scopeType === 'JURISDICTION' ? (
//                       <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
//                         <div>
//                           <label className="label text-xs">Jurisdiction Territory</label>
//                           <select
//                             value={jurisdictionState}
//                             onChange={(e) => setJurisdictionState(e.target.value)}
//                             className="input text-xs"
//                             required
//                           >
//                             <option value="">Choose Territory / State…</option>
//                             {JURISDICTIONS.map((s) => (
//                               <option key={s.value} value={s.value}>
//                                 {s.label}
//                               </option>
//                             ))}
//                           </select>
//                           <p className="text-[11px] text-text-muted dark:text-gray-400 mt-1">
//                             Choose <strong>National</strong> for presidential authority, or a specific State for state-level elections.
//                           </p>
//                         </div>

//                         {jurisdictionState !== 'NATIONAL' && (
//                           <TextInput
//                             label="Local Government Area (Optional)"
//                             value={jurisdictionLga}
//                             onChange={(e) => setJurisdictionLga(e.target.value)}
//                             placeholder="e.g. Ikeja (leave blank for entire state)"
//                           />
//                         )}
//                       </div>
//                     ) : (
//                       <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
//                         <div>
//                           <label className="label text-xs">Election Cycle</label>
//                           <select
//                             value={effectiveInviteCycleId}
//                             onChange={(e) => {
//                               setSelectedCycleId(e.target.value);
//                               setSelectedOfficeId('');
//                             }}
//                             className="input text-xs"
//                           >
//                             {availableCycles.map((c) => (
//                               <option key={c.id} value={c.id}>
//                                 {c.year} Election ({c.status})
//                               </option>
//                             ))}
//                           </select>
//                         </div>

//                         <div>
//                           <label className="label text-xs">Target Office</label>
//                           {allOfficesQuery.isPending ? (
//                             <p className="text-xs text-text-muted">Loading offices…</p>
//                           ) : !allOfficesQuery.data?.length ? (
//                             <div className="text-xs text-amber-600 dark:text-amber-400 space-y-1">
//                               <p>No offices exist in this cycle yet.</p>
//                               <Link to="/super-admin/offices" className="text-primary font-bold underline">
//                                 Create an office in Offices first →
//                               </Link>
//                             </div>
//                           ) : (
//                             <select
//                               value={selectedOfficeId}
//                               onChange={(e) => setSelectedOfficeId(e.target.value)}
//                               className="input text-xs"
//                               required
//                             >
//                               <option value="">Select office to assign…</option>
//                               {allOfficesQuery.data.map((o) => (
//                                 <option key={o.id} value={o.id}>
//                                   {o.type} — {o.jurisdictionValue} ({o.jurisdictionLevel})
//                                 </option>
//                               ))}
//                             </select>
//                           )}
//                         </div>
//                       </div>
//                     )}

//                     <TextInput
//                       label="Administrative Notes (Optional)"
//                       value={notes}
//                       onChange={(e) => setNotes(e.target.value)}
//                       placeholder="e.g. Authorized for national presidential registration"
//                     />

//                     {inviteError && (
//                       <div role="alert" className="p-3 rounded-md bg-danger-subtle border border-danger text-danger text-xs">
//                         {inviteError}
//                       </div>
//                     )}

//                     <div className="flex gap-3 pt-2">
//                       <Button type="submit" loading={inviteMutation.isPending} fullWidth>
//                         Send Invitation
//                       </Button>
//                       <Button variant="secondary" onClick={() => setShowInviteModal(false)} fullWidth>
//                         Cancel
//                       </Button>
//                     </div>
//                   </form>
//                 )}
//               </div>
//             </div>
//           </div>,
//           document.body
//         )}

//       {/* ── Assign Extra Scope Modal (portaled to body) ── */}
//       {scopeModalUser &&
//         createPortal(
//           <div
//             className="fixed inset-0 z-50 overflow-y-auto"
//             onClick={() => setScopeModalUser(null)}
//           >
//             <div className="min-h-[100dvh] bg-black/60 backdrop-blur-sm flex items-start justify-center p-4 py-6">
//               <div
//                 className="w-full max-w-lg bg-white dark:bg-surface-raisedDark rounded-xl p-6 sm:p-8 shadow-2xl space-y-4 border border-border dark:border-surface-borderDark"
//                 onClick={(e) => e.stopPropagation()}
//               >
//                 <div>
//                   <h2 className="text-2xl font-extrabold text-text dark:text-white">Assign Additional Scope</h2>
//                   <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
//                     Authorizing: <strong>{scopeModalUser.email}</strong>
//                   </p>
//                 </div>

//                 <form onSubmit={onAddScopeSubmit} noValidate className="space-y-4">
//                   <div>
//                     <label className="label">Scope Type</label>
//                     <div className="grid grid-cols-2 gap-2 mt-1">
//                       <button
//                         type="button"
//                         onClick={() => setExtraScopeType('JURISDICTION')}
//                         className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
//                           extraScopeType === 'JURISDICTION'
//                             ? 'bg-primary text-white border-primary shadow-sm'
//                             : 'border-border dark:border-surface-borderDark text-text-muted'
//                         }`}
//                       >
//                         Jurisdiction (Territory)
//                       </button>
//                       <button
//                         type="button"
//                         onClick={() => setExtraScopeType('OFFICE')}
//                         className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
//                           extraScopeType === 'OFFICE'
//                             ? 'bg-primary text-white border-primary shadow-sm'
//                             : 'border-border dark:border-surface-borderDark text-text-muted'
//                         }`}
//                       >
//                         Office Race
//                       </button>
//                     </div>
//                   </div>

//                   {extraScopeType === 'JURISDICTION' ? (
//                     <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
//                       <div>
//                         <label className="label text-xs">Territory / State</label>
//                         <select
//                           value={extraJurisdictionState}
//                           onChange={(e) => setExtraJurisdictionState(e.target.value)}
//                           className="input text-xs"
//                           required
//                         >
//                           <option value="">Choose Territory…</option>
//                           {JURISDICTIONS.map((s) => (
//                             <option key={s.value} value={s.value}>
//                               {s.label}
//                             </option>
//                           ))}
//                         </select>
//                         <p className="text-[11px] text-text-muted dark:text-gray-400 mt-1">
//                           Choose <strong>National</strong> for presidential races, or a State for gubernatorial races.
//                         </p>
//                       </div>

//                       {extraJurisdictionState !== 'NATIONAL' && (
//                         <TextInput
//                           label="Local Government Area (Optional)"
//                           value={extraJurisdictionLga}
//                           onChange={(e) => setExtraJurisdictionLga(e.target.value)}
//                           placeholder="e.g. Ikeja"
//                         />
//                       )}
//                     </div>
//                   ) : (
//                     <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
//                       <div>
//                         <label className="label text-xs">Election Cycle</label>
//                         <select
//                           value={effectiveExtraCycleId}
//                           onChange={(e) => {
//                             setExtraCycleId(e.target.value);
//                             setExtraOfficeId('');
//                           }}
//                           className="input text-xs"
//                         >
//                           {availableCycles.map((c) => (
//                             <option key={c.id} value={c.id}>
//                               {c.year} Election ({c.status})
//                             </option>
//                           ))}
//                         </select>
//                       </div>

//                       <div>
//                         <label className="label text-xs">Office</label>
//                         {extraOfficesQuery.isPending ? (
//                           <p className="text-xs text-text-muted">Loading offices…</p>
//                         ) : !extraOfficesQuery.data?.length ? (
//                           <p className="text-xs text-amber-600">No offices for this cycle yet.</p>
//                         ) : (
//                           <select
//                             value={extraOfficeId}
//                             onChange={(e) => setExtraOfficeId(e.target.value)}
//                             className="input text-xs"
//                             required
//                           >
//                             <option value="">Choose an office…</option>
//                             {extraOfficesQuery.data.map((o) => (
//                               <option key={o.id} value={o.id}>
//                                 {o.type} — {o.jurisdictionValue} ({o.jurisdictionLevel})
//                               </option>
//                             ))}
//                           </select>
//                         )}
//                       </div>
//                     </div>
//                   )}

//                   <TextInput
//                     label="Notes (Optional)"
//                     value={extraScopeNotes}
//                     onChange={(e) => setExtraScopeNotes(e.target.value)}
//                   />

//                   {scopeError && (
//                     <div role="alert" className="p-3 rounded-md bg-danger-subtle border border-danger text-danger text-xs">
//                       {scopeError}
//                     </div>
//                   )}

//                   <div className="flex gap-3 pt-2">
//                     <Button type="submit" loading={addScopeMutation.isPending} fullWidth>
//                       Assign Scope
//                     </Button>
//                     <Button variant="secondary" onClick={() => setScopeModalUser(null)} fullWidth>
//                       Cancel
//                     </Button>
//                   </div>
//                 </form>
//               </div>
//             </div>
//           </div>,
//           document.body
//         )}
//     </motion.div>
//   );
// }






import { useState, type FormEvent } from 'react';
import { createPortal } from 'react-dom';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { adminUsersApi, type AdminUser, type InviteAdminResponse } from '../../api/adminUsersApi';
import { adminApi } from '../../api/adminApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { NIGERIAN_STATES } from '../../constants/nigerianStates';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';

// Extended jurisdictions including Federal/National
const JURISDICTIONS = [
  { value: 'NATIONAL', label: 'National (Federal / Presidential)' },
  ...NIGERIAN_STATES,
];

export function AdminListPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);
  const qc = useQueryClient();

  // Invite Admin modal state
  const [showInviteModal, setShowInviteModal] = useState(false);
  const [email, setEmail] = useState('');
  const [scopeType, setScopeType] = useState<'OFFICE' | 'JURISDICTION'>('JURISDICTION');
  const [selectedCycleId, setSelectedCycleId] = useState('');
  const [selectedOfficeId, setSelectedOfficeId] = useState('');
  const [jurisdictionState, setJurisdictionState] = useState('');
  const [jurisdictionLga, setJurisdictionLga] = useState('');
  const [notes, setNotes] = useState('');
  const [inviteError, setInviteError] = useState<string | null>(null);
  const [inviteSuccess, setInviteSuccess] = useState<InviteAdminResponse | null>(null);

  // Invite Support Staff modal state
  const [showSupportModal, setShowSupportModal] = useState(false);
  const [supportEmail, setSupportEmail] = useState('');
  const [supportJurisdiction, setSupportJurisdiction] = useState('NATIONAL');
  const [supportNotes, setSupportNotes] = useState('Voter Identity Verification & Liveness Accreditation Desk');
  const [supportError, setSupportError] = useState<string | null>(null);
  const [supportSuccess, setSupportSuccess] = useState<string | null>(null);

  // Add scope modal state
  const [scopeModalUser, setScopeModalUser] = useState<AdminUser | null>(null);
  const [extraScopeType, setExtraScopeType] = useState<'OFFICE' | 'JURISDICTION'>('JURISDICTION');
  const [extraCycleId, setExtraCycleId] = useState('');
  const [extraOfficeId, setExtraOfficeId] = useState('');
  const [extraJurisdictionState, setExtraJurisdictionState] = useState('');
  const [extraJurisdictionLga, setExtraJurisdictionLga] = useState('');
  const [extraScopeNotes, setExtraScopeNotes] = useState('');
  const [scopeError, setScopeError] = useState<string | null>(null);

  // Load admins & staff
  const usersQuery = useQuery({
    queryKey: ['admin', 'users'],
    queryFn: () => adminUsersApi.list(),
    staleTime: 15_000,
  });

  // Load election cycles
  const cyclesQuery = useQuery({
    queryKey: ['admin-list', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 30_000,
  });

  const availableCycles = cyclesQuery.data?.filter((c) => c.status !== 'CLOSED') ?? [];
  const defaultCycleId = availableCycles[0]?.id ?? '';

  const effectiveInviteCycleId = selectedCycleId || defaultCycleId;
  const effectiveExtraCycleId = extraCycleId || defaultCycleId;

  // Load offices
  const allOfficesQuery = useQuery({
    queryKey: ['offices', 'all-for-mapping', effectiveInviteCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: effectiveInviteCycleId }),
    enabled: !!effectiveInviteCycleId,
    staleTime: 30_000,
  });

  const extraOfficesQuery = useQuery({
    queryKey: ['offices', 'all-for-extra', effectiveExtraCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: effectiveExtraCycleId }),
    enabled: !!effectiveExtraCycleId,
    staleTime: 30_000,
  });

  function formatScopeDisplay(scopeType: string, scopeValue: string): string {
    if (scopeType === 'OFFICE') {
      const office =
        allOfficesQuery.data?.find((o) => o.id === scopeValue) ||
        extraOfficesQuery.data?.find((o) => o.id === scopeValue);
      if (office) {
        return `${office.type} — ${office.jurisdictionValue} (${office.jurisdictionLevel})`;
      }
      return 'Electoral Office Scope';
    }

    if (scopeType === 'JURISDICTION') {
      if (scopeValue === 'NATIONAL') return 'National (Federation-Wide Mandate)';
      if (scopeValue.includes(':')) {
        const [state, lga] = scopeValue.split(':');
        return `${state} State (${lga} LGA)`;
      }
      return `${scopeValue} State (Full State Scope)`;
    }

    return scopeValue;
  }

  // Mutations
  const inviteMutation = useMutation({
    mutationFn: (payload: { email: string; scopeType: 'OFFICE' | 'JURISDICTION'; scopeValue: string; notes?: string }) =>
      adminUsersApi.invite(payload),
    onSuccess: (data) => {
      setInviteSuccess(data);
      setInviteError(null);
      setEmail('');
      setSelectedOfficeId('');
      setJurisdictionState('');
      setJurisdictionLga('');
      setNotes('');
      qc.invalidateQueries({ queryKey: ['admin', 'users'] });
    },
    onError: (err) => setInviteError(normalizeApiError(err).message),
  });

  const inviteSupportMutation = useMutation({
    mutationFn: (payload: { email: string; scopeType: 'JURISDICTION'; scopeValue: string; notes?: string }) =>
      adminUsersApi.invite(payload),
    onSuccess: () => {
      setSupportSuccess(`Support Officer credentials and verification desk access dispatched to ${supportEmail}`);
      setSupportError(null);
      setSupportEmail('');
      qc.invalidateQueries({ queryKey: ['admin', 'users'] });
      setTimeout(() => {
        setShowSupportModal(false);
        setSupportSuccess(null);
      }, 1800);
    },
    onError: (err) => setSupportError(normalizeApiError(err).message),
  });

  const suspendMutation = useMutation({
    mutationFn: (userId: string) => adminUsersApi.suspend(userId),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin', 'users'] }),
  });

  const reactivateMutation = useMutation({
    mutationFn: (userId: string) => adminUsersApi.reactivate(userId),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin', 'users'] }),
  });

  const revokeScopeMutation = useMutation({
    mutationFn: (assignmentId: string) => adminApi.deleteAssignment(assignmentId),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['admin', 'users'] });
    },
    onError: (err) => {
      alert(`Failed to revoke scope: ${normalizeApiError(err).message}`);
    },
  });

  const addScopeMutation = useMutation({
    mutationFn: (payload: { adminId: string; adminLoginId: string; scopeType: 'OFFICE' | 'JURISDICTION'; scopeValue: string; notes?: string }) =>
      adminApi.createAssignment(payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['admin', 'users'] });
      setScopeModalUser(null);
      setExtraOfficeId('');
      setExtraJurisdictionState('');
      setExtraJurisdictionLga('');
      setExtraScopeNotes('');
      setScopeError(null);
    },
    onError: (err) => setScopeError(normalizeApiError(err).message),
  });

  function onInviteSubmit(e: FormEvent) {
    e.preventDefault();
    setInviteError(null);
    if (!email.trim()) {
      setInviteError('Email address is required.');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setInviteError('Please enter a valid email address.');
      return;
    }

    let finalScopeValue = '';
    if (scopeType === 'OFFICE') {
      if (!selectedOfficeId) {
        setInviteError('Please select an office.');
        return;
      }
      finalScopeValue = selectedOfficeId;
    } else {
      if (!jurisdictionState) {
        setInviteError('Please select a jurisdiction.');
        return;
      }
      finalScopeValue =
        jurisdictionState === 'NATIONAL'
          ? 'NATIONAL'
          : jurisdictionLga.trim()
          ? `${jurisdictionState}:${jurisdictionLga.trim().toUpperCase()}`
          : jurisdictionState;
    }

    inviteMutation.mutate({
      email: email.trim(),
      scopeType,
      scopeValue: finalScopeValue,
      notes: notes.trim() || undefined,
    });
  }

  function onSupportSubmit(e: FormEvent) {
    e.preventDefault();
    setSupportError(null);
    if (!supportEmail.trim()) {
      setSupportError('Support email is required.');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(supportEmail.trim())) {
      setSupportError('Please enter a valid email address.');
      return;
    }

    inviteSupportMutation.mutate({
      email: supportEmail.trim(),
      scopeType: 'JURISDICTION',
      scopeValue: supportJurisdiction,
      notes: `[ROLE:SUPPORT] ${supportNotes.trim()}`,
    });
  }

  function onAddScopeSubmit(e: FormEvent) {
    e.preventDefault();
    if (!scopeModalUser) return;
    setScopeError(null);

    let finalScopeValue = '';
    if (extraScopeType === 'OFFICE') {
      if (!extraOfficeId) {
        setScopeError('Please select an office.');
        return;
      }
      finalScopeValue = extraOfficeId;
    } else {
      if (!extraJurisdictionState) {
        setScopeError('Please select a jurisdiction.');
        return;
      }
      finalScopeValue =
        extraJurisdictionState === 'NATIONAL'
          ? 'NATIONAL'
          : extraJurisdictionLga.trim()
          ? `${extraJurisdictionState}:${extraJurisdictionLga.trim().toUpperCase()}`
          : extraJurisdictionState;
    }

    addScopeMutation.mutate({
      adminId: scopeModalUser.userId,
      adminLoginId: scopeModalUser.loginId,
      scopeType: extraScopeType,
      scopeValue: finalScopeValue,
      notes: extraScopeNotes.trim() || undefined,
    });
  }

  if (!user || user.role !== 'SUPER_ADMIN') {
    return (
      <div className="p-6 text-center">
        <h1 className="text-xl font-bold">Access denied</h1>
        <p className="text-text-muted mt-1">Super Administrator privileges required.</p>
        <Link to="/" className="text-primary mt-2 inline-block">← Home</Link>
      </div>
    );
  }

  return (
    <motion.div
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="max-w-6xl mx-auto space-y-6"
    >
      <header className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <p className="text-xs uppercase font-bold text-primary tracking-wider">
            Super Admin Control Center
          </p>
          <h1 className="text-3xl font-extrabold text-text dark:text-white tracking-tight mt-1">
            Administrator & Support Accounts
          </h1>
          <p className="text-sm text-text-muted dark:text-gray-400 mt-1">
            Manage authorized electoral officers and verification support staff.
          </p>
        </div>

        {/* Action Button Row with "+ Add Support" */}
        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="secondary"
            onClick={() => {
              setShowSupportModal(true);
              setSupportSuccess(null);
              setSupportError(null);
            }}
            className="whitespace-nowrap"
          >
            + Add Support
          </Button>

          <Button
            onClick={() => {
              setShowInviteModal(true);
              setInviteSuccess(null);
              setInviteError(null);
            }}
            className="whitespace-nowrap"
          >
            + Invite New Admin
          </Button>
        </div>
      </header>

      <Disclaimer compact />

      {/* Admin & Support User Cards */}
      <section className="space-y-4">
        {usersQuery.isPending ? (
          <p className="text-text-muted dark:text-gray-400">Loading administrators and support staff…</p>
        ) : usersQuery.isError ? (
          <div role="alert" className="p-4 rounded-md bg-danger-subtle border border-danger text-danger text-sm">
            {normalizeApiError(usersQuery.error).message}
          </div>
        ) : !usersQuery.data?.length ? (
          <div className="card text-center p-8 text-text-muted dark:text-gray-400">
            No accounts found. Click <strong>+ Add Support</strong> or <strong>+ Invite New Admin</strong> above.
          </div>
        ) : (
          usersQuery.data.map((admin) => {
            const isSupport =
              admin.activeScopes?.some((s) => s.notes?.includes('[ROLE:SUPPORT]')) ||
              admin.email.toLowerCase().includes('support');

            return (
              <div
                key={admin.userId}
                className="card dark:bg-surface-raisedDark dark:border-surface-borderDark space-y-4"
              >
                <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-3">
                  <div>
                    <div className="flex items-center gap-2 flex-wrap">
                      <strong className="text-base text-text dark:text-white">{admin.email}</strong>

                      {isSupport && (
                        <span className="text-xs px-2.5 py-0.5 rounded-full font-bold bg-blue-100 text-blue-800 dark:bg-blue-950 dark:text-blue-300">
                          SUPPORT DESK
                        </span>
                      )}

                      <span
                        className={`text-xs px-2.5 py-0.5 rounded-full font-bold ${
                          admin.status === 'ACTIVE'
                            ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300'
                            : admin.status === 'SUSPENDED'
                            ? 'bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-300'
                            : 'bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300'
                        }`}
                      >
                        {admin.status}
                      </span>

                      {admin.firstLoginCompleted ? (
                        <span className="text-xs text-text-muted dark:text-gray-400">· Active Session</span>
                      ) : (
                        <span className="text-xs text-amber-600 dark:text-amber-400 font-semibold">
                          · First Login Pending
                        </span>
                      )}
                    </div>

                    <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                      Authorized Username: <strong className="text-text dark:text-gray-200">{admin.loginId}</strong>
                    </p>
                  </div>

                  <div className="flex items-center gap-2">
                    <Button
                      variant="secondary"
                      className="text-xs py-1.5 px-3 min-h-[36px]"
                      onClick={() => {
                        setScopeModalUser(admin);
                        setScopeError(null);
                      }}
                    >
                      + Assign Scope
                    </Button>

                    {admin.status !== 'ACTIVE' ? (
                      <Button
                        variant="primary"
                        className="text-xs py-1.5 px-3 min-h-[36px]"
                        onClick={() => reactivateMutation.mutate(admin.userId)}
                        loading={reactivateMutation.isPending && reactivateMutation.variables === admin.userId}
                      >
                        Activate Account
                      </Button>
                    ) : (
                      <Button
                        variant="danger"
                        className="text-xs py-1.5 px-3 min-h-[36px]"
                        onClick={() => suspendMutation.mutate(admin.userId)}
                        loading={suspendMutation.isPending && suspendMutation.variables === admin.userId}
                      >
                        Suspend
                      </Button>
                    )}
                  </div>
                </div>

                {/* Scopes List */}
                <div className="border-t border-border dark:border-surface-borderDark pt-3">
                  <span className="text-xs font-bold uppercase tracking-wider text-text-muted dark:text-gray-400">
                    Authorized Jurisdiction & Responsibilities ({admin.activeScopes?.length ?? 0})
                  </span>

                  {!admin.activeScopes?.length ? (
                    <p className="text-xs text-amber-600 dark:text-amber-400 mt-1">
                      No active scope assigned yet.
                    </p>
                  ) : (
                    <ul className="mt-2 space-y-1.5 list-none p-0">
                      {admin.activeScopes.map((scope) => (
                        <li
                          key={scope.assignmentId}
                          className="p-3 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark flex justify-between items-center text-xs"
                        >
                          <div>
                            <span className="font-bold text-primary mr-2 uppercase tracking-wide">
                              {scope.scopeType}:
                            </span>
                            <span className="font-semibold text-text dark:text-white">
                              {formatScopeDisplay(scope.scopeType, scope.scopeValue)}
                            </span>
                            {scope.notes && (
                              <span className="text-text-muted dark:text-gray-400 block mt-0.5">
                                Note: {scope.notes}
                              </span>
                            )}
                          </div>
                          <button
                            type="button"
                            onClick={() => revokeScopeMutation.mutate(scope.assignmentId)}
                            disabled={revokeScopeMutation.isPending}
                            className="text-danger hover:underline font-semibold ml-3"
                          >
                            Revoke
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>
            );
          })
        )}
      </section>

      {/* ── Add Support Modal (portaled to body) ── */}
      {showSupportModal &&
        createPortal(
          <div
            className="fixed inset-0 z-50 overflow-y-auto"
            onClick={() => setShowSupportModal(false)}
          >
            <div className="min-h-[100dvh] bg-black/60 backdrop-blur-sm flex items-start justify-center p-4 py-6">
              <div
                className="w-full max-w-lg bg-white dark:bg-surface-raisedDark rounded-xl p-6 sm:p-8 shadow-2xl space-y-4 border border-border dark:border-surface-borderDark"
                onClick={(e) => e.stopPropagation()}
              >
                <div>
                  <span className="text-xs font-bold uppercase tracking-wider text-primary">
                    Voter Verification Team
                  </span>
                  <h2 className="text-2xl font-extrabold text-text dark:text-white mt-1">
                    Add Support Staff
                  </h2>
                  <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                    Support Staff get access to the dedicated <strong>Voter Verification Queue</strong> and <strong>Live Results</strong>.
                  </p>
                </div>

                {supportSuccess ? (
                  <div className="space-y-4">
                    <div className="p-4 rounded-md bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-500 text-emerald-900 dark:text-emerald-200 text-sm font-bold">
                      ✓ {supportSuccess}
                    </div>
                    <Button onClick={() => setShowSupportModal(false)} fullWidth>
                      Close
                    </Button>
                  </div>
                ) : (
                  <form onSubmit={onSupportSubmit} noValidate className="space-y-4">
                    <TextInput
                      label="Support Staff Email Address"
                      type="email"
                      value={supportEmail}
                      onChange={(e) => setSupportEmail(e.target.value)}
                      placeholder="support.officer@voting.ng"
                      required
                    />

                    <div>
                      <label className="label text-xs">Assigned Verification Jurisdiction</label>
                      <select
                        value={supportJurisdiction}
                        onChange={(e) => setSupportJurisdiction(e.target.value)}
                        className="input text-xs"
                      >
                        {JURISDICTIONS.map((s) => (
                          <option key={s.value} value={s.value}>
                            {s.label}
                          </option>
                        ))}
                      </select>
                      <p className="text-[11px] text-text-muted dark:text-gray-400 mt-1">
                        Select <strong>National</strong> to authorize reviewing all voter submissions across Nigeria.
                      </p>
                    </div>

                    <TextInput
                      label="Support Role & Desk Description"
                      value={supportNotes}
                      onChange={(e) => setSupportNotes(e.target.value)}
                      placeholder="e.g. Identity and facial liveness reviewer"
                    />

                    {supportError && (
                      <div role="alert" className="p-3 rounded-md bg-danger-subtle border border-danger text-danger text-xs">
                        {supportError}
                      </div>
                    )}

                    <div className="flex gap-3 pt-2">
                      <Button type="submit" loading={inviteSupportMutation.isPending} fullWidth>
                        Add Support Officer
                      </Button>
                      <Button variant="secondary" onClick={() => setShowSupportModal(false)} fullWidth>
                        Cancel
                      </Button>
                    </div>
                  </form>
                )}
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* ── Invite Admin Modal (portaled to body) ── */}
      {showInviteModal &&
        createPortal(
          <div
            className="fixed inset-0 z-50 overflow-y-auto"
            onClick={() => setShowInviteModal(false)}
          >
            <div className="min-h-[100dvh] bg-black/60 backdrop-blur-sm flex items-start justify-center p-4 py-6">
              <div
                className="w-full max-w-lg bg-white dark:bg-surface-raisedDark rounded-xl p-6 sm:p-8 shadow-2xl space-y-4 border border-border dark:border-surface-borderDark"
                onClick={(e) => e.stopPropagation()}
              >
                <div>
                  <h2 className="text-2xl font-extrabold text-text dark:text-white">Invite Administrator</h2>
                  <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                    Creates an account and sends a temporary password with initial scope permissions.
                  </p>
                </div>

                {inviteSuccess ? (
                  <div className="space-y-4">
                    <div className="p-4 rounded-md bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-500 text-emerald-900 dark:text-emerald-200 text-sm space-y-2">
                      <p className="font-bold">✓ Administrator Created Successfully</p>
                      <p className="text-xs">{inviteSuccess.message}</p>
                      <p className="text-xs">
                        Temporary Password Expiration:{' '}
                        <strong>{new Date(inviteSuccess.tempPasswordExpiresAt).toLocaleString()}</strong>
                      </p>
                    </div>
                    <Button onClick={() => setShowInviteModal(false)} fullWidth>
                      Close
                    </Button>
                  </div>
                ) : (
                  <form onSubmit={onInviteSubmit} noValidate className="space-y-4">
                    <TextInput
                      label="Administrator Email Address"
                      type="email"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="admin@voting.ng"
                      required
                    />

                    <div>
                      <label className="label">Assignment Scope Type</label>
                      <div className="grid grid-cols-2 gap-2 mt-1">
                        <button
                          type="button"
                          onClick={() => setScopeType('JURISDICTION')}
                          className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
                            scopeType === 'JURISDICTION'
                              ? 'bg-primary text-white border-primary shadow-sm'
                              : 'border-border dark:border-surface-borderDark text-text-muted hover:bg-gray-50 dark:hover:bg-gray-800'
                          }`}
                        >
                          Jurisdiction (Recommended)
                        </button>
                        <button
                          type="button"
                          onClick={() => setScopeType('OFFICE')}
                          className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
                            scopeType === 'OFFICE'
                              ? 'bg-primary text-white border-primary shadow-sm'
                              : 'border-border dark:border-surface-borderDark text-text-muted hover:bg-gray-50 dark:hover:bg-gray-800'
                          }`}
                        >
                          Specific Office Race
                        </button>
                      </div>
                    </div>

                    {scopeType === 'JURISDICTION' ? (
                      <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
                        <div>
                          <label className="label text-xs">Jurisdiction Territory</label>
                          <select
                            value={jurisdictionState}
                            onChange={(e) => setJurisdictionState(e.target.value)}
                            className="input text-xs"
                            required
                          >
                            <option value="">Choose Territory / State…</option>
                            {JURISDICTIONS.map((s) => (
                              <option key={s.value} value={s.value}>
                                {s.label}
                              </option>
                            ))}
                          </select>
                        </div>

                        {jurisdictionState !== 'NATIONAL' && (
                          <TextInput
                            label="Local Government Area (Optional)"
                            value={jurisdictionLga}
                            onChange={(e) => setJurisdictionLga(e.target.value)}
                            placeholder="e.g. Ikeja (leave blank for entire state)"
                          />
                        )}
                      </div>
                    ) : (
                      <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
                        <div>
                          <label className="label text-xs">Election Cycle</label>
                          <select
                            value={effectiveInviteCycleId}
                            onChange={(e) => {
                              setSelectedCycleId(e.target.value);
                              setSelectedOfficeId('');
                            }}
                            className="input text-xs"
                          >
                            {availableCycles.map((c) => (
                              <option key={c.id} value={c.id}>
                                {c.year} Election ({c.status})
                              </option>
                            ))}
                          </select>
                        </div>

                        <div>
                          <label className="label text-xs">Target Office</label>
                          {allOfficesQuery.isPending ? (
                            <p className="text-xs text-text-muted">Loading offices…</p>
                          ) : !allOfficesQuery.data?.length ? (
                            <div className="text-xs text-amber-600 dark:text-amber-400 space-y-1">
                              <p>No offices exist in this cycle yet.</p>
                              <Link to="/super-admin/offices" className="text-primary font-bold underline">
                                Create an office in Offices first →
                              </Link>
                            </div>
                          ) : (
                            <select
                              value={selectedOfficeId}
                              onChange={(e) => setSelectedOfficeId(e.target.value)}
                              className="input text-xs"
                              required
                            >
                              <option value="">Select office to assign…</option>
                              {allOfficesQuery.data.map((o) => (
                                <option key={o.id} value={o.id}>
                                  {o.type} — {o.jurisdictionValue} ({o.jurisdictionLevel})
                                </option>
                              ))}
                            </select>
                          )}
                        </div>
                      </div>
                    )}

                    <TextInput
                      label="Administrative Notes (Optional)"
                      value={notes}
                      onChange={(e) => setNotes(e.target.value)}
                      placeholder="e.g. Authorized for national presidential registration"
                    />

                    {inviteError && (
                      <div role="alert" className="p-3 rounded-md bg-danger-subtle border border-danger text-danger text-xs">
                        {inviteError}
                      </div>
                    )}

                    <div className="flex gap-3 pt-2">
                      <Button type="submit" loading={inviteMutation.isPending} fullWidth>
                        Send Invitation
                      </Button>
                      <Button variant="secondary" onClick={() => setShowInviteModal(false)} fullWidth>
                        Cancel
                      </Button>
                    </div>
                  </form>
                )}
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* ── Assign Extra Scope Modal (portaled to body) ── */}
      {scopeModalUser &&
        createPortal(
          <div
            className="fixed inset-0 z-50 overflow-y-auto"
            onClick={() => setScopeModalUser(null)}
          >
            <div className="min-h-[100dvh] bg-black/60 backdrop-blur-sm flex items-start justify-center p-4 py-6">
              <div
                className="w-full max-w-lg bg-white dark:bg-surface-raisedDark rounded-xl p-6 sm:p-8 shadow-2xl space-y-4 border border-border dark:border-surface-borderDark"
                onClick={(e) => e.stopPropagation()}
              >
                <div>
                  <h2 className="text-2xl font-extrabold text-text dark:text-white">Assign Additional Scope</h2>
                  <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                    Authorizing: <strong>{scopeModalUser.email}</strong>
                  </p>
                </div>

                <form onSubmit={onAddScopeSubmit} noValidate className="space-y-4">
                  <div>
                    <label className="label">Scope Type</label>
                    <div className="grid grid-cols-2 gap-2 mt-1">
                      <button
                        type="button"
                        onClick={() => setExtraScopeType('JURISDICTION')}
                        className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
                          extraScopeType === 'JURISDICTION'
                            ? 'bg-primary text-white border-primary shadow-sm'
                            : 'border-border dark:border-surface-borderDark text-text-muted'
                        }`}
                      >
                        Jurisdiction (Territory)
                      </button>
                      <button
                        type="button"
                        onClick={() => setExtraScopeType('OFFICE')}
                        className={`p-2.5 rounded-md text-sm font-semibold border transition-colors ${
                          extraScopeType === 'OFFICE'
                            ? 'bg-primary text-white border-primary shadow-sm'
                            : 'border-border dark:border-surface-borderDark text-text-muted'
                        }`}
                      >
                        Office Race
                      </button>
                    </div>
                  </div>

                  {extraScopeType === 'JURISDICTION' ? (
                    <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
                      <div>
                        <label className="label text-xs">Territory / State</label>
                        <select
                          value={extraJurisdictionState}
                          onChange={(e) => setExtraJurisdictionState(e.target.value)}
                          className="input text-xs"
                          required
                        >
                          <option value="">Choose Territory…</option>
                          {JURISDICTIONS.map((s) => (
                            <option key={s.value} value={s.value}>
                              {s.label}
                            </option>
                          ))}
                        </select>
                      </div>

                      {extraJurisdictionState !== 'NATIONAL' && (
                        <TextInput
                          label="Local Government Area (Optional)"
                          value={extraJurisdictionLga}
                          onChange={(e) => setExtraJurisdictionLga(e.target.value)}
                          placeholder="e.g. Ikeja"
                        />
                      )}
                    </div>
                  ) : (
                    <div className="space-y-3 p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark">
                      <div>
                        <label className="label text-xs">Election Cycle</label>
                        <select
                          value={effectiveExtraCycleId}
                          onChange={(e) => {
                            setExtraCycleId(e.target.value);
                            setExtraOfficeId('');
                          }}
                          className="input text-xs"
                        >
                          {availableCycles.map((c) => (
                            <option key={c.id} value={c.id}>
                              {c.year} Election ({c.status})
                            </option>
                          ))}
                        </select>
                      </div>

                      <div>
                        <label className="label text-xs">Office</label>
                        {extraOfficesQuery.isPending ? (
                          <p className="text-xs text-text-muted">Loading offices…</p>
                        ) : !extraOfficesQuery.data?.length ? (
                          <p className="text-xs text-amber-600">No offices for this cycle yet.</p>
                        ) : (
                          <select
                            value={extraOfficeId}
                            onChange={(e) => setExtraOfficeId(e.target.value)}
                            className="input text-xs"
                            required
                          >
                            <option value="">Choose an office…</option>
                            {extraOfficesQuery.data.map((o) => (
                              <option key={o.id} value={o.id}>
                                {o.type} — {o.jurisdictionValue} ({o.jurisdictionLevel})
                              </option>
                            ))}
                          </select>
                        )}
                      </div>
                    </div>
                  )}

                  <TextInput
                    label="Notes (Optional)"
                    value={extraScopeNotes}
                    onChange={(e) => setExtraScopeNotes(e.target.value)}
                  />

                  {scopeError && (
                    <div role="alert" className="p-3 rounded-md bg-danger-subtle border border-danger text-danger text-xs">
                      {scopeError}
                    </div>
                  )}

                  <div className="flex gap-3 pt-2">
                    <Button type="submit" loading={addScopeMutation.isPending} fullWidth>
                      Assign Scope
                    </Button>
                    <Button variant="secondary" onClick={() => setScopeModalUser(null)} fullWidth>
                      Cancel
                    </Button>
                  </div>
                </form>
              </div>
            </div>
          </div>,
          document.body
        )}
    </motion.div>
  );
}
