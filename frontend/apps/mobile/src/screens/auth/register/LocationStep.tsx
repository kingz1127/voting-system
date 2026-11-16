import React from 'react';
import { Pressable, ScrollView, Text, View } from 'react-native';
import { Field } from '../../../components/Field';
import { Icon } from '../../../components/Icon';
import { SelectField } from '../../../components/PickerSheet';
import { Notice } from '../../../components/AuthScaffold';
import { NIGERIAN_STATES, SEEDED_LGAS, stateLabel } from '../../../constants/nigeria';
import { colors } from '../../../theme';
import { residenceState, type Errors, type RegisterForm } from './form';

const STATE_ITEMS = NIGERIAN_STATES.map((s) => ({ value: s, label: stateLabel(s) }));

export function LocationStep({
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
  const residence = residenceState(form);
  const seeded = residence ? SEEDED_LGAS[residence] : undefined;
  const lgaCovered = !!seeded?.some((l) => l.toLowerCase() === form.registeredLga.trim().toLowerCase());

  return (
    <View style={{ gap: 16 }}>
      <SelectField
        label="State of origin"
        icon="flag"
        value={form.stateOfOrigin}
        items={STATE_ITEMS}
        onChange={(v) => update({ stateOfOrigin: v as RegisterForm['stateOfOrigin'] })}
        error={errors.stateOfOrigin}
        disabled={busy}
      />
      <Field
        label="LGA of origin"
        icon="location_city"
        value={form.lgaOfOrigin}
        onChangeText={(v) => update({ lgaOfOrigin: v })}
        error={errors.lgaOfOrigin}
        autoCapitalize="words"
        editable={!busy}
      />

      <Pressable
        onPress={() => update({ sameState: !form.sameState })}
        disabled={busy}
        accessibilityRole="checkbox"
        accessibilityState={{ checked: form.sameState }}
        style={{ flexDirection: 'row', alignItems: 'center', gap: 10, minHeight: 44 }}
      >
        <View
          style={{
            width: 22,
            height: 22,
            borderRadius: 6,
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: form.sameState ? colors.primaryContainer : colors.surfaceLowest,
            borderWidth: 1.5,
            borderColor: form.sameState ? colors.primaryContainer : colors.border,
          }}
        >
          {form.sameState && <Icon name="check" size={16} color={colors.textOnContainer} />}
        </View>
        <Text style={{ color: colors.text, fontSize: 14 }}>I live in my state of origin</Text>
      </Pressable>

      {!form.sameState && (
        <SelectField
          label="State of residence"
          icon="home"
          value={form.stateOfResidence}
          items={STATE_ITEMS}
          onChange={(v) => update({ stateOfResidence: v as RegisterForm['stateOfResidence'] })}
          error={errors.stateOfResidence}
          disabled={busy}
        />
      )}

      <Field
        label="LGA where you will vote"
        icon="how_to_vote"
        value={form.registeredLga}
        onChangeText={(v) => update({ registeredLga: v })}
        error={errors.registeredLga}
        autoCapitalize="words"
        editable={!busy}
      />
      {seeded && (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} keyboardShouldPersistTaps="handled" contentContainerStyle={{ gap: 8 }} style={{ marginTop: -6 }}>
          {seeded.map((l) => {
            const on = l.toLowerCase() === form.registeredLga.trim().toLowerCase();
            return (
              <Pressable
                key={l}
                onPress={() => update({ registeredLga: l })}
                accessibilityRole="button"
                accessibilityState={{ selected: on }}
                style={{ paddingHorizontal: 12, height: 34, borderRadius: 999, alignItems: 'center', justifyContent: 'center', backgroundColor: on ? colors.primaryContainer : colors.surfaceHigh }}
              >
                <Text style={{ color: on ? colors.textOnContainer : colors.textMuted, fontSize: 13, fontWeight: '600' }}>{l}</Text>
              </Pressable>
            );
          })}
        </ScrollView>
      )}
      <Field
        label="Electoral ward"
        icon="place"
        value={form.registeredWard}
        onChangeText={(v) => update({ registeredWard: v })}
        error={errors.registeredWard}
        autoCapitalize="words"
        editable={!busy}
      />

      {residence !== '' && !lgaCovered && form.registeredLga.trim() !== '' && (
        <Notice icon="info">
          District data in this demo covers Lagos and Kano LGAs only. Outside those, your ballot will not include Senate or House of Representatives races.
        </Notice>
      )}
    </View>
  );
}
