import type { OfficeType } from '../../api/types.hub';
import { titleCase } from '../../utils/format';

export const OFFICE_META: Record<OfficeType, { label: string; short: string; icon: string }> = {
  PRESIDENT: { label: 'Presidential Election', short: 'Presidential', icon: 'flag' },
  GOVERNOR: { label: 'Gubernatorial Election', short: 'Gubernatorial', icon: 'domain' },
  SENATOR: { label: 'Senate', short: 'Senate', icon: 'account_balance' },
  HOUSE_OF_REPS: { label: 'House of Representatives', short: 'House of Reps', icon: 'gavel' },
  CHAIRMAN: { label: 'LGA Chairmanship', short: 'Chairman', icon: 'groups' },
  COUNCILLOR: { label: 'Ward Councillor', short: 'Councillor', icon: 'person_pin' },
};

export function officeMeta(t: string) {
  return OFFICE_META[t as OfficeType] ?? { label: titleCase(t), short: titleCase(t), icon: 'how_to_vote' };
}
