import React, { useEffect, useState } from "react";
import { Alert, ScrollView, Text, View } from "react-native";
import { ActionButton } from "../../../components/ActionButton";
import { Notice } from "../../../components/AuthScaffold";
import { SectionError } from "../../../components/SectionError";
import { Skeleton } from "../../../components/Skeleton";
import { useChainAudit } from "../../../hooks/useChainAudit";
import { useContestOffices } from "../../../hooks/useContestOffices";
import {
  useReceiptCheck,
  type ReceiptStatus,
} from "../../../hooks/useReceiptCheck";
import type { useVoterHub } from "../../../hooks/useVoterHub";
import { colors, radius } from "../../../theme";
import {
  CONFIRM_ABOVE_ENTRIES,
  failureText,
  shortHash,
  sizeEstimate,
} from "../../../utils/auditText";          // ← three levels up
import { formatDateTime, formatNumber, titleCase } from "../../../utils/format";
import { OfficeTabs } from "../ballot/OfficeTabs";
import { Card, ResultRow, Stat } from "./AuditParts";   // ← same folder
import { officeMeta } from "../officeMeta";

type Hub = ReturnType<typeof useVoterHub>;

const RECEIPT_ROW: Record<
  ReceiptStatus,
  { tone: "good" | "bad" | "neutral" | "wait"; title: string; detail?: string }
> = {
  checking: { tone: "wait", title: "Checking…" },
  counted: {
    tone: "good",
    title: "Counted",
    detail: "The tally has processed this receipt.",
  },
  pending: {
    tone: "wait",
    title: "Not counted yet",
    detail: "Votes are processed in the background. Check again in a moment.",
  },
  withdrawn: {
    tone: "bad",
    title: "Withdrawn",
    detail: "This election was force-closed and its votes were withdrawn.",
  },
  error: {
    tone: "neutral",
    title: "Could not check",
    detail: "Check your connection and try again.",
  },
};

export function AuditScreen({ hub, visible }: { hub: Hub; visible: boolean }) {
  const { profile, cycle } = hub;
  const cyc = cycle.data;
  const me = profile.data;
  const { offices, failed } = useContestOffices(hub);

  const [activeId, setActiveId] = useState<string | null>(null);
  useEffect(() => {
    if (
      offices.length &&
      (!activeId || !offices.some((o) => o.officeId === activeId))
    )
      setActiveId(offices[0].officeId);
  }, [offices, activeId]);
  const office = offices.find((o) => o.officeId === activeId) ?? null;

  const audit = useChainAudit(
    cyc,
    office?.officeId ?? null,
    visible && !!cyc && !!office,
  );
  const receipts = useReceiptCheck(me?.id ?? null, cyc?.id ?? null, visible);
  const state = audit.state;

  function confirmFull(total: number) {
    if (total <= CONFIRM_ABOVE_ENTRIES) return audit.startFull();
    Alert.alert(
      "Download the whole chain?",
      `This contest has ${formatNumber(total)} entries (${sizeEstimate(total)}). Wi-Fi is recommended. You can cancel at any time.`,
      [
        { text: "Cancel", style: "cancel" },
        { text: "Verify", onPress: () => void audit.startFull() },
      ],
    );
  }

  const wrap = (node: React.ReactNode) => (
    <ScrollView contentContainerStyle={{ padding: 16, gap: 14 }}>
      {node}
    </ScrollView>
  );
  if (cycle.status === "loading" && !cyc)
    return wrap(<Skeleton height={140} radius={16} />);
  if (cycle.status === "error")
    return wrap(
      <SectionError
        message={cycle.error ?? "Could not load the election."}
        onRetry={hub.retry}
      />,
    );
  if (!cyc)
    return wrap(
      <Notice icon="event_busy">No election has been scheduled yet.</Notice>,
    );

  const meta = office ? officeMeta(office.officeType) : null;

  return (
    <View style={{ flex: 1 }}>
      <View style={{ paddingTop: 14, gap: 12 }}>
        <View style={{ paddingHorizontal: 16, gap: 2 }}>
          <Text style={{ color: colors.text, fontSize: 22, fontWeight: "700" }}>
            Audit &amp; Verification
          </Text>
          <Text style={{ color: colors.textMuted, fontSize: 13 }}>
            Check for yourself that the tally was not changed.
          </Text>
        </View>
        {offices.length > 0 && (
          <OfficeTabs
            offices={offices}
            votedIds={new Set()}
            activeId={activeId}
            onChange={setActiveId}
          />
        )}
      </View>

      <ScrollView
        showsVerticalScrollIndicator={false}
        contentContainerStyle={{ padding: 16, gap: 14, paddingBottom: 32 }}
      >
        {/* ---------------- receipts ---------------- */}
        <Card title="Your ballot receipts" icon="receipt_long">
          {receipts.receipts.length === 0 ? (
            <Text
              style={{ color: colors.textMuted, fontSize: 13, lineHeight: 19 }}
            >
              Receipts for votes you cast on this phone appear here, with
              whether the tally counted them. A receipt proves you voted; it can
              never show who you voted for.
            </Text>
          ) : (
            <>
              {receipts.receipts.map((r) => (
                <View
                  key={r.ballotToken}
                  style={{
                    gap: 6,
                    paddingBottom: 10,
                    borderBottomWidth: 1,
                    borderBottomColor: colors.border,
                  }}
                >
                  <Text
                    style={{
                      color: colors.text,
                      fontSize: 14,
                      fontWeight: "700",
                    }}
                  >
                    {officeMeta(r.officeType).label} ·{" "}
                    {titleCase(r.jurisdictionValue)}
                  </Text>
                  <Text
                    selectable
                    style={{
                      color: colors.secondary,
                      fontSize: 12,
                      fontWeight: "700",
                    }}
                  >
                    {r.ballotToken}
                  </Text>
                  <Text style={{ color: colors.textMuted, fontSize: 12 }}>
                    Cast {formatDateTime(r.castAt)}
                  </Text>
                  <ResultRow
                    {...RECEIPT_ROW[
                      receipts.status[r.ballotToken] ?? "checking"
                    ]}
                  />
                </View>
              ))}
              <ActionButton
                tone="ghost"
                label="Check again"
                icon="refresh"
                loading={receipts.loading}
                onPress={() => void receipts.recheck()}
              />
            </>
          )}
        </Card>

        {/* ---------------- tally chain ---------------- */}
        {offices.length === 0 && failed && (
          <SectionError
            message="Could not load the contests."
            onRetry={hub.retry}
          />
        )}
        {offices.length === 0 && !failed && (
          <Notice icon="info">
            No contests are available for this election yet.
          </Notice>
        )}

        {state.kind === "notClosed" && (
          <Notice icon="lock_clock">{`The tally audit opens when voting closes (${formatDateTime(cyc.endDateTime)}). Counts stay private until then so they cannot sway voters.`}</Notice>
        )}
        {state.kind === "withdrawn" && (
          <View
            accessibilityRole="alert"
            style={{
              padding: 16,
              gap: 6,
              borderRadius: radius.xl,
              backgroundColor: colors.dangerSubtle,
            }}
          >
            <Text
              style={{ color: colors.danger, fontSize: 16, fontWeight: "800" }}
            >
              Election force-closed
            </Text>
            <Text style={{ color: colors.text, fontSize: 14, lineHeight: 20 }}>
              {`A Super Admin closed this election early${cyc.closeReason ? `: "${cyc.closeReason}"` : ""}. Its votes and tally were withdrawn, so there is nothing to audit.`}
            </Text>
          </View>
        )}
        {state.kind === "loading" && <Skeleton height={180} radius={16} />}
        {state.kind === "error" && (
          <SectionError
            message={state.message}
            onRetry={() => void audit.recheck()}
          />
        )}
        {state.kind === "empty" && (
          <Notice icon="info">No votes were counted in this contest.</Notice>
        )}

        {state.kind === "ready" && meta && (
          <Card title={`${meta.label}: tally chain`} icon="link">
            <View style={{ flexDirection: "row", gap: 12 }}>
              <Stat label="Entries" value={formatNumber(state.total)} />
              <Stat
                label="Chain head"
                value={`#${formatNumber(state.headSequence)}`}
              />
            </View>
            <View style={{ gap: 2 }}>
              <Text
                style={{
                  color: colors.textMuted,
                  fontSize: 11,
                  fontWeight: "700",
                  letterSpacing: 0.6,
                }}
              >
                HEAD FINGERPRINT
              </Text>
              <Text
                selectable
                accessibilityLabel={`Head fingerprint ${state.headHash}`}
                style={{ color: colors.text, fontSize: 12 }}
              >
                {shortHash(state.headHash)}
              </Text>
              <Text style={{ color: colors.textDisabled, fontSize: 11 }}>
                Press and hold to copy the full value.
              </Text>
            </View>

            {state.quick.failure ? (
              <ResultRow
                tone="bad"
                title="Problem found"
                detail={failureText(state.quick.failure)}
              />
            ) : !state.quick.endsAtHead ? (
              <ResultRow
                tone="bad"
                title="Chain does not end at its real head"
                detail="The last entry checked is not the head the server reports."
              />
            ) : (
              <ResultRow
                tone="good"
                title="Verified on your phone"
                detail={`Re-computed ${formatNumber(state.quick.verified)} entr${state.quick.verified === 1 ? "y" : "ies"}${state.quick.fromStart ? " from the very first" : " at the end of the chain"}. Every fingerprint matches and each link points at the one before.`}
              />
            )}

            {state.quick.matchesPublished === true && (
              <ResultRow
                tone="good"
                title="Matches the published results"
                detail="The chain head equals the fingerprint published with the results by a separate service."
              />
            )}
            {state.quick.matchesPublished === false && (
              <ResultRow
                tone="bad"
                title="Does NOT match the published results"
                detail="The chain head differs from the fingerprint published with the results. Treat the results as unverified."
              />
            )}
            {state.quick.matchesPublished === null && (
              <ResultRow
                tone="neutral"
                title="Published fingerprint not available"
                detail="The 7-day public results window may have ended, so the head could not be compared."
              />
            )}

            {/* ---- full verification ---- */}
            <View style={{ height: 1, backgroundColor: colors.border }} />
            <Text
              style={{ color: colors.text, fontSize: 14, fontWeight: "700" }}
            >
              Full verification
            </Text>
            <Text
              style={{ color: colors.textMuted, fontSize: 13, lineHeight: 19 }}
            >
              Re-checks every entry from the start and recomputes each
              candidate's final count to compare with the published results.
              Download size: {sizeEstimate(state.total)}.
            </Text>

            {audit.progress ? (
              <View style={{ gap: 8 }}>
                <View
                  style={{
                    height: 8,
                    borderRadius: 4,
                    backgroundColor: colors.surfaceHighest,
                    overflow: "hidden",
                  }}
                >
                  <View
                    style={{
                      width: `${Math.min(100, (audit.progress.done / Math.max(1, audit.progress.total)) * 100)}%`,
                      height: "100%",
                      backgroundColor: colors.primary,
                    }}
                  />
                </View>
                <Text
                  accessibilityLiveRegion="polite"
                  style={{
                    color: colors.textMuted,
                    fontSize: 12,
                    textAlign: "center",
                  }}
                >
                  {formatNumber(audit.progress.done)} of{" "}
                  {formatNumber(audit.progress.total)} entries verified
                </Text>
                <ActionButton
                  tone="ghost"
                  label="Cancel"
                  onPress={audit.cancelFull}
                />
              </View>
            ) : (
              <ActionButton
                label={audit.full ? "Verify again" : "Verify every entry"}
                icon="fact_check"
                onPress={() => confirmFull(state.total)}
              />
            )}

            {!!audit.fullError && (
              <Notice icon="info" tone="danger">
                {audit.fullError}
              </Notice>
            )}

            {audit.full && (
              <View style={{ gap: 10 }}>
                {audit.full.failure ? (
                  <ResultRow
                    tone="bad"
                    title="Problem found"
                    detail={failureText(audit.full.failure)}
                  />
                ) : !audit.full.endsAtHead ? (
                  <ResultRow
                    tone="bad"
                    title="Chain does not end at its real head"
                    detail="The entries received do not end at the head the server reports."
                  />
                ) : (
                  <ResultRow
                    tone="good"
                    title={`All ${formatNumber(audit.full.verified)} entries verified`}
                    detail="No entry was altered, removed, reordered or forged."
                  />
                )}
                {audit.full.countsMatch === true && (
                  <ResultRow
                    tone="good"
                    title="Final counts match the published results"
                    detail="Each candidate's count recomputed from the chain equals the published number."
                  />
                )}
                {audit.full.countsMatch === false &&
                  audit.full.differing.map((d) => (
                    <ResultRow
                      key={d.candidateId}
                      tone="bad"
                      title={`Candidate ${d.candidateId.slice(0, 8)}: counts differ`}
                      detail={`Chain says ${formatNumber(d.chain)}, published results say ${formatNumber(d.published)}.`}
                    />
                  ))}
                {audit.full.countsMatch === null && (
                  <ResultRow
                    tone="neutral"
                    title="No published counts to compare"
                    detail="The chain itself is consistent, but the published results are no longer available."
                  />
                )}
              </View>
            )}
          </Card>
        )}

        <Text
          style={{
            color: colors.textDisabled,
            fontSize: 11,
            lineHeight: 16,
            textAlign: "center",
          }}
        >
          This proves the tally was not altered after it was written. It does
          not check that every voter was eligible or that your own choice was
          recorded as you intended: receipts are deliberately unlinkable to who
          you voted for.
        </Text>
      </ScrollView>
    </View>
  );
}
