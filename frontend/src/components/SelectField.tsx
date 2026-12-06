import { useState } from 'react';
import { Pressable, ScrollView, Text, View } from 'react-native';
import { ListOption } from './ListOption';
import { PickerModal, pickerStyles } from './PickerModal';

type Props = {
  label: string;
  value: string;
  options: { label: string; value: string }[];
  onChange: (value: string) => void;
};

export function SelectField({ label, value, options, onChange }: Props) {
  const [open, setOpen] = useState(false);
  const selectedLabel = options.find(option => option.value === value)?.label;

  return (
    <View style={pickerStyles.container}>
      <Text style={pickerStyles.label}>{label}</Text>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityValue={{ text: selectedLabel }}
        onPress={() => setOpen(true)}
        style={pickerStyles.field}
      >
        <Text style={pickerStyles.value}>{selectedLabel}</Text>
        <Text style={pickerStyles.label}>⌄</Text>
      </Pressable>
      <PickerModal visible={open} title={label} onClose={() => setOpen(false)}>
        <ScrollView>
          {options.map(option => (
            <ListOption
              key={option.value}
              title={option.label}
              onPress={() => {
                onChange(option.value);
                setOpen(false);
              }}
            />
          ))}
        </ScrollView>
      </PickerModal>
    </View>
  );
}
