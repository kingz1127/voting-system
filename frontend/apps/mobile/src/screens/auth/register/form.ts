import type { NigerianState } from '../../../constants/nigeria';
import { validateNewPassword } from '../../../utils/password';

/** Field names match the backend DTOs (identity + voter registration). */
export interface RegisterForm {
  fullName: string;
  dateOfBirth: string; // yyyy-MM-dd
  age: number | null;
  email: string;
  password: string;
  confirm: string;
  stateOfOrigin: NigerianState | '';
  lgaOfOrigin: string;
  /** UI only: "I live in my state of origin". */
  sameState: boolean;
  stateOfResidence: NigerianState | '';
  registeredLga: string;
  registeredWard: string;
  selfieRef: string;
}

export const EMPTY_FORM: RegisterForm = {
  fullName: '',
  dateOfBirth: '',
  age: null,
  email: '',
  password: '',
  confirm: '',
  stateOfOrigin: '',
  lgaOfOrigin: '',
  sameState: true,
  stateOfResidence: '',
  registeredLga: '',
  registeredWard: '',
  selfieRef: '',
};

export type Errors = Partial<Record<string, string>>;

export const STEP_LABELS = ['Identity', 'Location', 'Face', 'Review'];

/** Which wizard step owns each backend field (for jumping to the right step on a 400). */
export const FIELD_STEP: Record<string, number> = {
  fullName: 0,
  dateOfBirth: 0,
  email: 0,
  password: 0,
  stateOfOrigin: 1,
  lgaOfOrigin: 1,
  stateOfResidence: 1,
  registeredState: 1,
  registeredLga: 1,
  registeredWard: 1,
  selfieRef: 2,
};

export function residenceState(f: RegisterForm): NigerianState | '' {
  return f.sameState ? f.stateOfOrigin : f.stateOfResidence;
}

const EMAIL_RE = /^\S+@\S+\.\S+$/;

export function validateStep(step: number, f: RegisterForm): Errors {
  const e: Errors = {};
  if (step === 0) {
    if (!f.fullName.trim()) e.fullName = 'Enter your full legal name.';
    else if (f.fullName.trim().length > 200) e.fullName = 'Name is too long.';
    if (!f.dateOfBirth) e.dateOfBirth = 'Select your date of birth.';
    if (!EMAIL_RE.test(f.email.trim())) e.email = 'Enter a valid email address.';
    const p = validateNewPassword(f.password, f.confirm);
    if (p.newPassword) e.password = p.newPassword;
    if (p.confirm) e.confirm = p.confirm;
  }
  if (step === 1) {
    if (!f.stateOfOrigin) e.stateOfOrigin = 'Select your state of origin.';
    if (!f.lgaOfOrigin.trim()) e.lgaOfOrigin = 'Enter your LGA of origin.';
    if (!f.sameState && !f.stateOfResidence) e.stateOfResidence = 'Select your state of residence.';
    if (!f.registeredLga.trim()) e.registeredLga = 'Enter the LGA where you will vote.';
    if (!f.registeredWard.trim()) e.registeredWard = 'Enter your electoral ward.';
  }
  if (step === 2) {
    if (!f.selfieRef) e.selfieRef = 'Complete the face check to continue.';
  }
  return e;
}
