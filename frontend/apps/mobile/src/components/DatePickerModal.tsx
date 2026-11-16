import React, { useEffect, useRef, useState } from 'react';
import { Modal, Pressable, ScrollView, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors, radius } from '../theme';
import { ActionButton } from './ActionButton';

interface Props {
  visible: boolean;
  onClose: () => void;
  /** formatted = yyyy-MM-dd (the backend format), age = exact full years today */
  onSelectDate: (formatted: string, age: number) => void;
  /** yyyy-MM-dd to start from */
  initial?: string;
}

const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
const ROW = 44;
const VIEW_H = ROW * 5;
const MIN_AGE = 18; // backend AgeValidator: >= 18 years

function exactAge(y: number, m: number, d: number, now = new Date()): number {
  let a = now.getFullYear() - y;
  if (now.getMonth() < m || (now.getMonth() === m && now.getDate() < d)) a -= 1;
  return a;
}

function Column({ items, index, onPick, width }: { items: string[]; index: number; onPick: (i: number) => void; width: number }) {
  const ref = useRef<ScrollView>(null);
  useEffect(() => {
    ref.current?.scrollTo({ y: Math.max(0, index * ROW - ROW * 2), animated: false });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  return (
    <ScrollView ref={ref} style={{ height: VIEW_H, width }} showsVerticalScrollIndicator={false} nestedScrollEnabled>
      {items.map((label, i) => {
        const on = i === index;
        return (
          <Pressable
            key={label}
            onPress={() => onPick(i)}
            accessibilityRole="button"
            accessibilityState={{ selected: on }}
            style={{ height: ROW, alignItems: 'center', justifyContent: 'center', borderRadius: radius.md, backgroundColor: on ? colors.primarySubtle : 'transparent' }}
          >
            <Text style={{ color: on ? colors.primary : colors.textMuted, fontSize: on ? 17 : 15, fontWeight: on ? '700' : '400' }}>{label}</Text>
          </Pressable>
        );
      })}
    </ScrollView>
  );
}

export function DatePickerModal({ visible, onClose, onSelectDate, initial }: Props) {
  const insets = useSafeAreaInsets();
  const now = new Date();
  const maxYear = now.getFullYear() - MIN_AGE;
  const years = Array.from({ length: 83 }, (_, i) => maxYear - i); // 18..100 years old

  const init = initial && /^\d{4}-\d{2}-\d{2}$/.test(initial) ? initial.split('-').map(Number) : null;
  const [year, setYear] = useState(init ? init[0] : maxYear - 7);
  const [month, setMonth] = useState(init ? init[1] - 1 : 0);
  const [day, setDay] = useState(init ? init[2] : 1);

  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const safeDay = Math.min(day, daysInMonth);
  const age = exactAge(year, month, safeDay);
  const eligible = age >= MIN_AGE;

  function confirm() {
    if (!eligible) return;
    const f = `${year}-${String(month + 1).padStart(2, '0')}-${String(safeDay).padStart(2, '0')}`;
    onSelectDate(f, age);
    onClose();
  }

  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={onClose} statusBarTranslucent>
      <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={onClose} accessibilityLabel="Close" />
      <View style={{ backgroundColor: colors.surfaceHigh, borderTopLeftRadius: 20, borderTopRightRadius: 20, padding: 16, paddingBottom: insets.bottom + 16, gap: 12 }}>
        <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest }} />
        <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>Date of birth</Text>

        <View style={{ flexDirection: 'row', gap: 6, justifyContent: 'space-between' }}>
          <Column key={`d${daysInMonth}`} width={64} items={Array.from({ length: daysInMonth }, (_, i) => String(i + 1))} index={safeDay - 1} onPick={(i) => setDay(i + 1)} />
          <Column width={130} items={MONTHS} index={month} onPick={setMonth} />
          <Column width={84} items={years.map(String)} index={years.indexOf(year)} onPick={(i) => setYear(years[i])} />
        </View>

        <Text style={{ color: eligible ? colors.textMuted : colors.danger, fontSize: 13, textAlign: 'center' }} accessibilityRole={eligible ? undefined : 'alert'}>
          {eligible ? `${age} years old` : `You must be at least ${MIN_AGE} years old to register.`}
        </Text>
        <ActionButton label="Confirm" icon="check" disabled={!eligible} onPress={confirm} />
      </View>
    </Modal>
  );
}
