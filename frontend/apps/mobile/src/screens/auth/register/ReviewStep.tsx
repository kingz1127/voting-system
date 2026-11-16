import React from 'react';
import { Pressable, Text, View } from 'react-native';
import { Icon } from '../../../components/Icon';
import { Notice } from '../../../components/AuthScaffold';
import { stateLabel } from '../../../constants/nigeria';
import { colors } from '../../../theme';
import { residenceState, type RegisterForm } from './form';

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', gap: 12, paddingVertical: 6 }}>
      <Text style={{ color: colors.textMuted, fontSize: 13 }}>{label}</Text>
      <Text style={{ color: colors.text, fontSize: 13, fontWeight: '600', flexShrink: 1, textAlign: 'right' }}>{value}</Text>
    </View>
  );
}

function Section({ title, onEdit, children }: { title: string; onEdit: () => void; children: React.ReactNode }) {
  return (
    <View style={{ padding: 14, borderRadius: 14, backgroundColor: colors.surface }}>
      <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
        <Text style={{ color: colors.primary, fontSize: 12, fontWeight: '700', letterSpacing: 0.8, textTransform: 'uppercase' }}>{title}</Text>
        <Pressable onPress={onEdit} hitSlop={10} accessibilityRole="button" accessibilityLabel={`Edit ${title}`} style={{ flexDirection: 'row', alignItems: 'center', gap: 4 }}>
          <Icon name="edit" size={14} color={colors.secondary} />
          <Text style={{ color: colors.secondary, fontSize: 12, fontWeight: '600' }}>Edit</Text>
        </Pressable>
      </View>
      {children}
    </View>
  );
}

export function ReviewStep({ form, onEdit }: { form: RegisterForm; onEdit: (step: number) => void }) {
  const res = residenceState(form);
  return (
    <View style={{ gap: 12 }}>
      <Section title="Identity" onEdit={() => onEdit(0)}>
        <Row label="Name" value={form.fullName.trim()} />
        <Row label="Date of birth" value={form.dateOfBirth} />
        <Row label="Email" value={form.email.trim().toLowerCase()} />
      </Section>
      <Section title="Location" onEdit={() => onEdit(1)}>
        <Row label="State of origin" value={form.stateOfOrigin ? stateLabel(form.stateOfOrigin) : ''} />
        <Row label="LGA of origin" value={form.lgaOfOrigin.trim()} />
        <Row label="State of residence" value={res ? stateLabel(res) : ''} />
        <Row label="Voting LGA" value={form.registeredLga.trim()} />
        <Row label="Ward" value={form.registeredWard.trim()} />
      </Section>
      <Section title="Face check" onEdit={() => onEdit(2)}>
        <Row label="Status" value={form.selfieRef ? 'Verified' : 'Missing'} />
      </Section>
      <Notice icon="mark_email_read">
        After you submit, we email a 6-digit code to confirm your address. A support officer then reviews your application and your Voter ID is emailed on approval.
      </Notice>
    </View>
  );
}
