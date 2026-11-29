import { useCallback, useMemo, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Banner, Button, Screen, SelectField, TextField } from '../../components';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useApiResource } from '../../hooks/useApiResource';
import {
  ANOMALY_LABELS,
  Anomaly,
  AnomalyReview,
  anomalyService,
  ReviewOutcome,
} from '../../services/anomalyService';
import { colors, fontSize, radius, spacing } from '../../theme';
import {
  addDays,
  formatCurrency,
  formatIsoDate,
  startOfDay,
  toIsoDate,
} from '../../utils/procurementAnalytics';

type Period = '30d' | '90d' | '12m';

const PERIOD_OPTIONS: { label: string; value: Period }[] = [
  { label: 'Last 30 days', value: '30d' },
  { label: 'Last 90 days', value: '90d' },
  { label: 'Last 12 months', value: '12m' },
];

const PERIOD_DAYS: Record<Period, number> = { '30d': 30, '90d': 90, '12m': 365 };

const OUTCOME_LABELS: Record<ReviewOutcome, string> = {
  VALID: 'Marked valid',
  ERROR: 'Marked as error',
};

type Props = {
  /** Injectable for tests; defaults to the current date. */
  today?: Date;
};

/** "1.5 kg", "12" */
function formatQuantity(quantity: number, unit: string | null): string {
  const value = Number(quantity.toFixed(3)).toString();
  return unit ? `${value} ${unit}` : value;
}

/** "11/29" from an ISO instant, in the device's time zone. */
function shortDate(instant: string): string {
  const date = new Date(instant);
  if (Number.isNaN(date.getTime())) return instant;
  return `${String(date.getMonth() + 1).padStart(2, '0')}/${String(date.getDate()).padStart(2, '0')}`;
}

/**
 * Procurement anomalies (Story #42).
 *
 * Lists purchases that differ significantly from the item's purchasing history (unusually high quantity,
 * spend or unit cost, or a likely duplicate entry), each with its item, purchaser, date, amount and the
 * reason it was flagged. A manager reviews an anomaly by marking it valid or an error, with an optional
 * note; it then moves to the review history, which is kept as audit history.
 */
export function AnomaliesScreen({ today: todayProp }: Props) {
  const today = useMemo(() => startOfDay(todayProp ?? new Date()), [todayProp]);
  const [period, setPeriod] = useState<Period>('90d');
  const start = toIsoDate(addDays(today, -(PERIOD_DAYS[period] - 1)));
  const end = toIsoDate(today);

  const loader = useCallback(
    async (signal: AbortSignal) => {
      const [report, reviews] = await Promise.all([
        anomalyService.list(start, end, signal),
        anomalyService.reviews(signal),
      ]);
      return { anomalies: report.anomalies, reviews };
    },
    [start, end],
  );
  const { data, error, loading, retry } = useApiResource(loader);

  // Reviews made on this screen, shown at once without reloading everything
  const [reviewedHere, setReviewedHere] = useState<AnomalyReview[]>([]);
  const [reviewing, setReviewing] = useState<number | null>(null);

  const open = (data?.anomalies ?? []).filter(
    a => !reviewedHere.some(r => r.transactionId === a.transactionId),
  );
  const history = [
    ...reviewedHere.filter(r => !data?.reviews.some(saved => saved.id === r.id)),
    ...(data?.reviews ?? []),
  ];

  const onReviewed = (review: AnomalyReview) => {
    setReviewedHere(current => [review, ...current]);
    setReviewing(null);
  };

  return (
    <Screen title="Anomalies">
      <SelectField
        label="Period"
        value={period}
        options={PERIOD_OPTIONS}
        onChange={value => setPeriod(value as Period)}
      />

      <ApiLoadState loading={loading} error={error} retry={retry} />

      {data && !error ? (
        <>
          {open.length === 0 ? (
            <Text style={styles.muted}>No unusual purchases in this period.</Text>
          ) : (
            open.map(anomaly => (
              <AnomalyCard
                key={anomaly.transactionId}
                anomaly={anomaly}
                reviewing={reviewing === anomaly.transactionId}
                onStartReview={() => setReviewing(anomaly.transactionId)}
                onCancel={() => setReviewing(null)}
                onReviewed={onReviewed}
              />
            ))
          )}

          <Text accessibilityRole="header" style={styles.heading}>
            Review history
          </Text>
          {history.length === 0 ? (
            <Text style={styles.muted}>No anomalies have been reviewed yet.</Text>
          ) : (
            history.map(review => <HistoryRow key={review.id} review={review} />)
          )}
        </>
      ) : null}
    </Screen>
  );
}

type CardProps = {
  anomaly: Anomaly;
  reviewing: boolean;
  onStartReview: () => void;
  onCancel: () => void;
  onReviewed: (review: AnomalyReview) => void;
};

function AnomalyCard({ anomaly, reviewing, onStartReview, onCancel, onReviewed }: CardProps) {
  const [note, setNote] = useState('');
  const [saving, setSaving] = useState<ReviewOutcome | null>(null);
  const [error, setError] = useState('');

  const title = `${anomaly.itemName} · ${anomaly.types.map(t => ANOMALY_LABELS[t]).join(', ')}`;

  const submit = async (outcome: ReviewOutcome) => {
    setSaving(outcome);
    setError('');
    try {
      onReviewed(await anomalyService.markReviewed(anomaly.transactionId, outcome, note));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not save the review.');
      setSaving(null);
    }
  };

  return (
    <View style={styles.card} testID={`anomaly-${anomaly.transactionId}`}>
      <View style={styles.cardHeader}>
        <Text style={styles.cardTitle}>{title}</Text>
        {!reviewing ? (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={`Review ${anomaly.itemName} purchase`}
            onPress={onStartReview}
            style={({ pressed }) => [styles.reviewButton, pressed && styles.pressed]}
          >
            <Text style={styles.reviewButtonText}>Review</Text>
          </Pressable>
        ) : null}
      </View>

      <Text style={styles.detail}>
        {`${formatIsoDate(anomaly.date)} · Purchased by ${anomaly.purchaser}`}
      </Text>
      <Text style={styles.detail}>
        {`${formatQuantity(anomaly.quantity, anomaly.unit)} × ${formatCurrency(anomaly.unitCost)} = ${formatCurrency(anomaly.amount)}`}
        {anomaly.supplier ? ` · ${anomaly.supplier}` : ''}
      </Text>
      {anomaly.reasons.map(reason => (
        <Text key={reason} style={styles.reason}>
          {`• ${reason}`}
        </Text>
      ))}

      {reviewing ? (
        <View style={styles.reviewPanel}>
          <TextField
            label="Note (optional)"
            placeholder="What did you find?"
            value={note}
            onChangeText={setNote}
            maxLength={500}
          />
          {error ? <Banner variant="error" message={error} /> : null}
          <Button
            title="Mark valid"
            onPress={() => submit('VALID')}
            loading={saving === 'VALID'}
            disabled={saving !== null}
          />
          <View style={styles.gap} />
          <Button
            title="Mark as error"
            variant="outline"
            onPress={() => submit('ERROR')}
            loading={saving === 'ERROR'}
            disabled={saving !== null}
          />
          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Cancel review"
            onPress={onCancel}
            disabled={saving !== null}
            style={styles.cancel}
          >
            <Text style={styles.cancelText}>Cancel</Text>
          </Pressable>
        </View>
      ) : null}
    </View>
  );
}

function HistoryRow({ review }: { review: AnomalyReview }) {
  return (
    <View style={styles.historyRow} testID={`review-${review.id}`}>
      <Text style={styles.historyTitle}>
        {`${shortDate(review.reviewedAt)}  ${OUTCOME_LABELS[review.outcome]} - ${review.reviewedBy}`}
      </Text>
      <Text style={styles.historyDetail}>
        {`${review.itemName} · ${formatCurrency(review.amount)} · ${formatIsoDate(review.purchaseDate)} · ${review.purchaser}`}
      </Text>
      <Text style={styles.historyDetail}>
        {review.types.map(t => ANOMALY_LABELS[t]).join(', ')}
      </Text>
      {review.note ? <Text style={styles.historyNote}>{`“${review.note}”`}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  muted: { color: colors.muted, fontSize: fontSize.body, marginBottom: spacing.md },
  heading: {
    fontSize: fontSize.button,
    fontWeight: '600',
    color: colors.text,
    marginTop: spacing.lg,
    marginBottom: spacing.md,
  },
  card: {
    backgroundColor: colors.warningLight,
    borderRadius: radius,
    padding: spacing.md,
    marginBottom: spacing.md,
  },
  cardHeader: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, marginBottom: spacing.xs },
  cardTitle: { flex: 1, color: colors.warning, fontSize: fontSize.body, fontWeight: '500' },
  reviewButton: {
    backgroundColor: colors.primary,
    borderRadius: radius,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
  },
  reviewButtonText: { color: colors.white, fontSize: fontSize.body, fontWeight: '600' },
  pressed: { opacity: 0.8 },
  detail: { color: colors.text, fontSize: fontSize.small, marginTop: 2 },
  reason: { color: colors.muted, fontSize: fontSize.small, marginTop: spacing.xs },
  reviewPanel: { marginTop: spacing.md },
  gap: { height: spacing.sm },
  cancel: { alignItems: 'center', paddingVertical: spacing.md },
  cancelText: { color: colors.muted, fontSize: fontSize.body },
  historyRow: {
    backgroundColor: colors.inputBackground,
    borderRadius: radius,
    padding: spacing.md,
    marginBottom: spacing.sm,
  },
  historyTitle: { color: colors.text, fontSize: fontSize.body },
  historyDetail: { color: colors.muted, fontSize: fontSize.small, marginTop: 2 },
  historyNote: { color: colors.text, fontSize: fontSize.small, marginTop: spacing.xs, fontStyle: 'italic' },
});
