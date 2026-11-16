import React, { useState } from 'react';
import { Pressable, Text, View } from 'react-native';
import { Field } from '../../../components/Field';
import { Icon } from '../../../components/Icon';
import { PasswordStrength } from '../../../components/PasswordStrength';
import { DatePickerModal } from '../../../components/DatePickerModal';
import { colors, radius } from '../../../theme';
import type { Errors, RegisterForm } from './form';

export function IdentityStep({
  form,
  update,
  errors,
  busy,
}: {
  form: RegisterForm;
  update: (p: Partial<RegisterForm>) => void;
  errors: Errors;
  busy: boolean;
}) {
  const [picker, setPicker] = useState(false);
  return (
    <View style={{ gap: 16 }}>
      <Field
        label="Full legal name"
        icon="person"
        value={form.fullName}
        onChangeText={(v) => update({ fullName: v })}
        error={errors.fullName}
        autoCapitalize="words"
        autoComplete="name"
        textContentType="name"
        editable={!busy}
      />

      <View style={{ gap: 6 }}>
        <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '600', letterSpacing: 0.6, textTransform: 'uppercase' }}>
          Date of birth (18+)
        </Text>
        <Pressable
          onPress={() => setPicker(true)}
          disabled={busy}
          accessibilityRole="button"
          accessibilityLabel={`Date of birth: ${form.dateOfBirth || 'not set'}`}
          style={{
            height: 48,
            flexDirection: 'row',
            alignItems: 'center',
            borderRadius: radius.md,
            paddingHorizontal: 12,
            backgroundColor: colors.surfaceLowest,
            borderWidth: 1,
            borderColor: errors.dateOfBirth ? colors.danger : 'transparent',
          }}
        >
          <Icon name="event" size={20} color={colors.textMuted} style={{ marginRight: 10 }} />
          <Text style={{ flex: 1, color: form.dateOfBirth ? colors.text : colors.textDisabled, fontSize: 15 }}>
            {form.dateOfBirth ? `${form.dateOfBirth}  ·  ${form.age} yrs` : 'Select date'}
          </Text>
          <Icon name="expand_more" size={22} color={colors.textMuted} />
        </Pressable>
        {!!errors.dateOfBirth && <Text accessibilityRole="alert" style={{ color: colors.danger, fontSize: 12 }}>{errors.dateOfBirth}</Text>}
      </View>

      <Field
        label="Email"
        icon="mail"
        value={form.email}
        onChangeText={(v) => update({ email: v })}
        error={errors.email}
        keyboardType="email-address"
        autoCapitalize="none"
        autoCorrect={false}
        autoComplete="email"
        textContentType="emailAddress"
        editable={!busy}
      />

      <Field
        label="Create password"
        icon="lock"
        value={form.password}
        onChangeText={(v) => update({ password: v })}
        error={errors.password}
        revealable
        autoCapitalize="none"
        autoComplete="new-password"
        textContentType="newPassword"
        editable={!busy}
      />
      <PasswordStrength value={form.password} />
      <Field
        label="Confirm password"
        icon="lock"
        value={form.confirm}
        onChangeText={(v) => update({ confirm: v })}
        error={errors.confirm}
        revealable
        autoCapitalize="none"
        autoComplete="new-password"
        textContentType="newPassword"
        editable={!busy}
      />

      <DatePickerModal
        visible={picker}
        initial={form.dateOfBirth}
        onClose={() => setPicker(false)}
        onSelectDate={(f, age) => update({ dateOfBirth: f, age })}
      />
    </View>
  );
}
