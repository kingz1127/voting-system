import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { voterAdminApi } from '../../api/voterAdminApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { NIGERIAN_STATES } from '../../constants/nigerianStates';

export function SuperAdminVotersPage() {
  const [selectedState, setSelectedState] = useState<string>('ALL');
  const [selectedLga, setSelectedLga] = useState<string>('');
  const [searchTerm, setSearchTerm] = useState<string>('');

  const votersQuery = useQuery({
    queryKey: ['admin', 'voters', 'approved', selectedState, selectedLga, searchTerm],
    queryFn: () =>
      voterAdminApi.listApprovedVoters({
        state: selectedState,
        lga: selectedLga,
        search: searchTerm,
      }),
    staleTime: 10_000,
  });

  const nationalQuery = useQuery({
    queryKey: ['admin', 'voters', 'national-total'],
    queryFn: () => voterAdminApi.listApprovedVoters(),
    staleTime: 30_000,
  });

  const voters = votersQuery.data ?? [];
  const nationalTotal = nationalQuery.data?.length ?? voters.length;

  const stateTotal =
    selectedState === 'ALL'
      ? nationalTotal
      : (nationalQuery.data ?? []).filter(
          (v) => v.registeredState.toUpperCase() === selectedState.toUpperCase()
        ).length;

  return (
    <div className="space-y-6">
      <header className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <span className="text-xs uppercase font-bold tracking-wider text-primary">
            Super Administrator Authority
          </span>
          <h1 className="text-3xl font-extrabold text-text dark:text-white mt-1">
            Approved Voters National Registry
          </h1>
          <p className="text-sm text-text-muted dark:text-gray-400">
            Authoritative database of accredited citizens with permanent Voter IDs.
          </p>
        </div>
      </header>

      <Disclaimer compact />

      {/* Aggregate Counts */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-4 border-l-4 border-l-primary">
          <span className="text-xs uppercase font-bold text-text-muted dark:text-gray-400">
            Total Accredited (National)
          </span>
          <div className="flex items-center justify-between mt-2">
            <span className="text-3xl font-extrabold text-primary dark:text-emerald-400">
              {nationalQuery.isPending ? '…' : nationalTotal.toLocaleString()}
            </span>
            <span className="text-2xl">🇳🇬</span>
          </div>
          <span className="text-[11px] text-text-muted dark:text-gray-400 mt-1 block">
            Accredited voters nationwide
          </span>
        </div>

        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-4 border-l-4 border-l-blue-500">
          <span className="text-xs uppercase font-bold text-text-muted dark:text-gray-400">
            State Total ({selectedState === 'ALL' ? 'National' : selectedState})
          </span>
          <div className="flex items-center justify-between mt-2">
            <span className="text-3xl font-extrabold text-blue-600 dark:text-blue-400">
              {nationalQuery.isPending ? '…' : stateTotal.toLocaleString()}
            </span>
            <span className="text-2xl">🏛️</span>
          </div>
          <span className="text-[11px] text-text-muted dark:text-gray-400 mt-1 block">
            Accredited in selected state
          </span>
        </div>

        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-4 border-l-4 border-l-emerald-500">
          <span className="text-xs uppercase font-bold text-text-muted dark:text-gray-400">
            Filtered Match
          </span>
          <div className="flex items-center justify-between mt-2">
            <span className="text-3xl font-extrabold text-emerald-600 dark:text-emerald-400">
              {votersQuery.isPending ? '…' : voters.length.toLocaleString()}
            </span>
            <span className="text-2xl">📍</span>
          </div>
          <span className="text-[11px] text-text-muted dark:text-gray-400 mt-1 block">
            Matching current filters
          </span>
        </div>
      </div>

      {/* Filter Controls */}
      <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-4 flex flex-wrap gap-4 items-center">
        <div className="flex-1 min-w-[200px]">
          <label className="block text-xs font-bold text-text-muted dark:text-gray-400 mb-1">
            Filter by State
          </label>
          <select
            value={selectedState}
            onChange={(e) => {
              setSelectedState(e.target.value);
              setSelectedLga('');
            }}
            className="input w-full text-xs"
          >
            <option value="ALL">All Nigerian States (National)</option>
            {NIGERIAN_STATES.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
        </div>

        <div className="flex-1 min-w-[200px]">
          <label className="block text-xs font-bold text-text-muted dark:text-gray-400 mb-1">
            Filter by LGA
          </label>
          <input
            type="text"
            placeholder="e.g. Ikeja, Garki…"
            value={selectedLga}
            onChange={(e) => setSelectedLga(e.target.value)}
            className="input w-full text-xs"
          />
        </div>

        <div className="flex-1 min-w-[220px]">
          <label className="block text-xs font-bold text-text-muted dark:text-gray-400 mb-1">
            Search Voter ID or Legal Name
          </label>
          <input
            type="text"
            placeholder="Search VTR-... or citizen name"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            className="input w-full text-xs"
          />
        </div>
      </div>

      {/* Table */}
      <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark overflow-x-auto">
        {votersQuery.isPending ? (
          <div className="p-8 text-center text-text-muted">Loading voter register…</div>
        ) : votersQuery.isError ? (
          <div className="p-4 bg-danger-subtle text-danger border border-danger text-xs rounded-md">
            {normalizeApiError(votersQuery.error).message}
          </div>
        ) : voters.length === 0 ? (
          <div className="p-8 text-center text-text-muted">
            No approved voters match the selected filter criteria.
          </div>
        ) : (
          <table className="w-full text-left text-xs">
            <thead className="bg-gray-50 dark:bg-surface-dark border-b border-border dark:border-surface-borderDark text-text-muted dark:text-gray-400 font-bold uppercase tracking-wider">
              <tr>
                <th className="p-3.5">Official Voter ID</th>
                <th className="p-3.5">Citizen Legal Name</th>
                <th className="p-3.5">State & LGA</th>
                <th className="p-3.5">Ward</th>
                <th className="p-3.5">Accredited At</th>
                <th className="p-3.5 text-right">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border dark:divide-surface-borderDark text-text dark:text-gray-200">
              {voters.map((voter) => (
                <tr key={voter.id} className="hover:bg-gray-50/50 dark:hover:bg-surface-dark/50">
                  <td className="p-3.5">
                    <span className="font-mono font-bold text-primary dark:text-emerald-400">
                      {voter.voterId ?? 'PENDING_ISSUE'}
                    </span>
                    <span className="text-[10px] text-text-muted dark:text-gray-400 block font-mono">
                      {voter.appIdentityNumber}
                    </span>
                  </td>
                  <td className="p-3.5 font-bold text-text dark:text-white">
                    {voter.fullName}
                  </td>
                  <td className="p-3.5">
                    <span className="font-bold text-text dark:text-white">{voter.registeredState}</span>
                    <span className="text-text-muted dark:text-gray-400 block text-[11px]">{voter.registeredLga}</span>
                  </td>
                  <td className="p-3.5 font-medium">{voter.registeredWard}</td>
                  <td className="p-3.5 text-text-muted dark:text-gray-400">
                    {voter.verifiedAt ? new Date(voter.verifiedAt).toLocaleString() : 'N/A'}
                  </td>
                  <td className="p-3.5 text-right">
                    <span className="inline-flex items-center gap-1 text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300">
                      ✓ ACCREDITED
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}