import React, { useMemo, useState } from 'react';
import { FlatList, Modal, Pressable, Text, TextInput, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors, radius } from '../theme';
import { Icon } from './Icon';

export interface PickerItem {
  value: string;
  label: string;
}

/** Bottom sheet with optional search. */
export function PickerSheet({
  visible,
  title,
  items,
  selected,
  onSelect,
  onClose,
  searchable = true,
}: {
  visible: boolean;
  title: string;
  items: PickerItem[];
  selected?: string;
  onSelect: (value: string) => void;
  onClose: () => void;
  searchable?: boolean;
}) {
  const insets = useSafeAreaInsets();
  const [q, setQ] = useState('');
  const data = useMemo(() => {
    const t = q.trim().toLowerCase();
    return t ? items.filter((i) => i.label.toLowerCase().includes(t)) : items;
  }, [q, items]);

  function close() {
    setQ('');
    onClose();
  }

  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={close} statusBarTranslucent>
      <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={close} accessibilityLabel="Close" />
      <View
        style={{
          maxHeight: '75%',
          backgroundColor: colors.surfaceHigh,
          borderTopLeftRadius: 20,
          borderTopRightRadius: 20,
          paddingTop: 10,
          paddingBottom: insets.bottom + 8,
        }}
      >
        <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest, marginBottom: 10 }} />
        <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700', paddingHorizontal: 20, marginBottom: 10 }}>{title}</Text>
        {searchable && (
          <View
            style={{ marginHorizontal: 16, marginBottom: 8, flexDirection: 'row', alignItems: 'center', gap: 8, paddingHorizontal: 12, height: 44, borderRadius: radius.md, backgroundColor: colors.surfaceLowest }}
          >
            <Icon name="search" size={18} color={colors.textMuted} />
            <TextInput
              value={q}
              onChangeText={setQ}
              placeholder="Search"
              placeholderTextColor={colors.textDisabled}
              selectionColor={colors.primary}
              autoCorrect={false}
              style={{ flex: 1, color: colors.text, fontSize: 15, paddingVertical: 0 }}
            />
          </View>
        )}
        <FlatList
          data={data}
          keyExtractor={(i) => i.value}
          keyboardShouldPersistTaps="handled"
          ListEmptyComponent={<Text style={{ color: colors.textMuted, textAlign: 'center', padding: 24 }}>No matches</Text>}
          renderItem={({ item }) => {
            const on = item.value === selected;
            return (
              <Pressable
                onPress={() => {
                  setQ('');
                  onSelect(item.value);
                }}
                accessibilityRole="button"
                accessibilityState={{ selected: on }}
                style={{ minHeight: 48, paddingHorizontal: 20, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', backgroundColor: on ? colors.primarySubtle : 'transparent' }}
              >
                <Text style={{ color: on ? colors.primary : colors.text, fontSize: 15, fontWeight: on ? '700' : '400' }}>{item.label}</Text>
                {on && <Icon name="check" size={18} color={colors.primary} />}
              </Pressable>
            );
          }}
        />
      </View>
    </Modal>
  );
}

/** Tappable field that opens a PickerSheet. */
export function SelectField({
  label,
  icon,
  value,
  placeholder = 'Select',
  items,
  onChange,
  error,
  disabled,
}: {
  label: string;
  icon?: string;
  value: string;
  placeholder?: string;
  items: PickerItem[];
  onChange: (v: string) => void;
  error?: string;
  disabled?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const shown = items.find((i) => i.value === value)?.label;
  return (
    <View style={{ gap: 6 }}>
      <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '600', letterSpacing: 0.6, textTransform: 'uppercase' }}>{label}</Text>
      <Pressable
        disabled={disabled}
        onPress={() => setOpen(true)}
        accessibilityRole="button"
        accessibilityLabel={`${label}: ${shown ?? placeholder}`}
        style={{
          height: 48,
          flexDirection: 'row',
          alignItems: 'center',
          borderRadius: radius.md,
          paddingHorizontal: 12,
          backgroundColor: colors.surfaceLowest,
          borderWidth: 1,
          borderColor: error ? colors.danger : 'transparent',
          opacity: disabled ? 0.5 : 1,
        }}
      >
        {icon && <Icon name={icon} size={20} color={colors.textMuted} style={{ marginRight: 10 }} />}
        <Text style={{ flex: 1, color: shown ? colors.text : colors.textDisabled, fontSize: 15 }}>{shown ?? placeholder}</Text>
        <Icon name="expand_more" size={22} color={colors.textMuted} />
      </Pressable>
      {!!error && <Text accessibilityRole="alert" style={{ color: colors.danger, fontSize: 12 }}>{error}</Text>}
      <PickerSheet
        visible={open}
        title={label}
        items={items}
        selected={value}
        onSelect={(v) => {
          onChange(v);
          setOpen(false);
        }}
        onClose={() => setOpen(false)}
      />
    </View>
  );
}
