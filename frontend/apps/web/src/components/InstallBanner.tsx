import { INSTALL_LINKS } from '../constants/installLinks';
import { colors, radius, spacing, typography } from '../theme';

function qrUrl(target: string) {
  return `https://api.qrserver.com/v1/create-qr-code/?size=200x200&data=${encodeURIComponent(target)}`;
}

export function InstallBanner() {
  return (
    <section
      aria-label="Install the mobile app to register"
      style={{
        marginTop: spacing[4],
        padding: spacing[5],
        background: colors.surfaceRaised,
        border: `1px solid ${colors.border}`,
        borderRadius: radius.lg,
      }}
    >
      <header style={{ marginBottom: spacing[4], textAlign: 'center' }}>
        <p
          style={{
            margin: 0,
            color: colors.primary,
            fontSize: typography.size.xs,
            fontWeight: 700,
            textTransform: 'uppercase',
            letterSpacing: 0.5,
          }}
        >
          Required for registration
        </p>
        <h2 style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xl }}>
          Install the app to register
        </h2>
        <p
          style={{
            margin: `${spacing[2]}px auto 0`,
            maxWidth: 460,
            color: colors.textMuted,
            fontSize: typography.size.sm,
          }}
        >
          Voter registration requires the mobile app. The app captures your
          identity selfie and binds your registration to this device — this
          cannot be done in the browser.
        </p>
      </header>

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
          gap: spacing[3],
        }}
      >
        <PlatformCard
          label="Android"
          caption="Android 6.0 (API 23) and up"
          target={INSTALL_LINKS.android}
          buttonLabel="Download APK"
          alt="Android install QR"
        />
        <PlatformCard
          label="iOS"
          caption="Install via TestFlight"
          target={INSTALL_LINKS.ios}
          buttonLabel="Open TestFlight"
          alt="iOS install QR"
        />
      </div>

      <p
        style={{
          margin: `${spacing[4]}px 0 0`,
          fontSize: typography.size.xs,
          color: colors.textMuted,
          textAlign: 'center',
        }}
      >
        Open the app and tap <strong>Register</strong> on its welcome screen to
        begin your voter application.
      </p>
    </section>
  );
}

function PlatformCard({
  label,
  caption,
  target,
  buttonLabel,
  alt,
}: {
  label: string;
  caption: string;
  target: string;
  buttonLabel: string;
  alt: string;
}) {
  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        gap: spacing[2],
        padding: spacing[4],
        border: `1px solid ${colors.border}`,
        borderRadius: radius.md,
        background: colors.surface,
      }}
    >
      <p
        style={{
          margin: 0,
          color: colors.primary,
          fontSize: typography.size.xs,
          fontWeight: 700,
          textTransform: 'uppercase',
          letterSpacing: 0.5,
        }}
      >
        {label}
      </p>
      <img
        src={qrUrl(target)}
        alt={alt}
        width={150}
        height={150}
        style={{ background: '#fff', padding: 6, border: `1px solid ${colors.border}`, borderRadius: radius.sm }}
      />
      <p style={{ margin: 0, fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' }}>
        {caption}
      </p>
      <a
        href={target}
        target="_blank"
        rel="noreferrer"
        style={{
          display: 'inline-block',
          marginTop: spacing[1],
          background: colors.primary,
          color: colors.textOnContainer,
          borderRadius: radius.md,
          padding: `${spacing[2]}px ${spacing[4]}px`,
          fontWeight: 600,
          fontSize: typography.size.sm,
          textDecoration: 'none',
        }}
      >
        {buttonLabel}
      </a>
    </div>
  );
}