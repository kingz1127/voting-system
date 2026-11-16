/**
 * !! VERIFY AGAINST com.votingapp.common.enums.NigerianState !!
 * That enum was not in the files provided. Only LAGOS and ABIA are confirmed
 * from your code; the rest follow the standard UPPER_SNAKE naming. If any
 * value differs (e.g. FCT vs ABUJA), fix it here: this is the only place.
 */
export const NIGERIAN_STATES = [
  'ABIA', 'ADAMAWA', 'AKWA_IBOM', 'ANAMBRA', 'BAUCHI', 'BAYELSA', 'BENUE', 'BORNO',
  'CROSS_RIVER', 'DELTA', 'EBONYI', 'EDO', 'EKITI', 'ENUGU', 'FCT', 'GOMBE', 'IMO',
  'JIGAWA', 'KADUNA', 'KANO', 'KATSINA', 'KEBBI', 'KOGI', 'KWARA', 'LAGOS', 'NASARAWA',
  'NIGER', 'OGUN', 'ONDO', 'OSUN', 'OYO', 'PLATEAU', 'RIVERS', 'SOKOTO', 'TARABA',
  'YOBE', 'ZAMFARA',
] as const;

export type NigerianState = (typeof NIGERIAN_STATES)[number];

export function stateLabel(s: string): string {
  if (s === 'FCT') return 'FCT (Abuja)';
  return s
    .split('_')
    .map((w) => w.charAt(0) + w.slice(1).toLowerCase())
    .join(' ');
}

/**
 * LGAs that exist in voter-service `lga_mapping` (V4__seed_lga_mapping.sql).
 * A voter whose registeredLga is not listed gets NO Senate / House of Reps
 * races on their ballot (documented limitation of the demo data).
 */
export const SEEDED_LGAS: Partial<Record<NigerianState, string[]>> = {
  LAGOS: [
    'Agege', 'Ajeromi-Ifelodun', 'Alimosho', 'Amuwo-Odofin', 'Badagry', 'Ifako-Ijaiye',
    'Ikeja', 'Mushin', 'Ojo', 'Oshodi-Isolo', 'Apapa', 'Eti-Osa', 'Lagos Island',
    'Lagos Mainland', 'Surulere', 'Epe', 'Ibeju-Lekki', 'Ikorodu', 'Kosofe', 'Somolu',
  ],
  KANO: [
    'Kano Municipal', 'Fagge', 'Dala', 'Gwale', 'Tarauni', 'Nassarawa', 'Ungogo',
    'Kumbotso', 'Dawakin Kudu', 'Madobi',
  ],
};
