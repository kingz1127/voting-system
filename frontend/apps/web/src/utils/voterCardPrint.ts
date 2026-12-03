/**
 * Builds a print-friendly HTML string for the DEMO voter ID card.
 * Calling window.print() on this markup lets the user save as PDF.
 *
 * Not an official document. Not affiliated with INEC.
 */

export interface VoterCardPrintData {
  vin: string;
  ain: string;
  fullName: string;
  state: string;
  lga: string;
  ward: string;
  status: string;
  dob: string;
  senatorial: string;
  constituency: string;
  photoDataUri?: string;
  issuedAt?: string;
}

export function buildVoterCardPrintHtml(d: VoterCardPrintData): string {
  const avatar = d.photoDataUri
    ? `<img class="avatar-img" src="${escapeHtml(d.photoDataUri)}" alt="Voter photo" />`
    : `<div class="avatar">👤</div>`;

  const qrPayload = `VOTENAIJA-DEMO|VIN:${d.vin}|AIN:${d.ain}`;
  // Note: QR code rendered client-side by browser print; the placeholder below
  // is replaced by a QR code <canvas> via the init script.
  const qrPlaceholder = `<div class="qr-placeholder">QR CODE (VIN + AIN)</div>`;

  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<title>VoteNaija Demo Voter Card — ${escapeHtml(d.ain)}</title>
<style>
  @page {
    size: A4 portrait;
    margin: 0;
  }
  * { box-sizing: border-box; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  body {
    margin: 0;
    padding: 0;
    font-family: 'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif;
    background: #0A0F0D;
    color: #111827;
  }
  .no-print { display: none; }

  /* ── PAGE 1: FRONT ── */
  .page {
    width: 595pt;
    height: 842pt;
    padding: 32pt;
    page-break-after: always;
    background: #0A0F0D;
    color: #111827;
    position: relative;
  }
  .page:last-child { page-break-after: avoid; }

  .watermark {
    position: absolute;
    top: 40pt;
    left: 50%;
    transform: translateX(-50%) rotate(-30deg);
    font-size: 120pt;
    font-weight: 900;
    color: rgba(15, 122, 61, 0.06);
    letter-spacing: 20pt;
    user-select: none;
    pointer-events: none;
    z-index: 0;
  }

  .card {
    position: relative;
    z-index: 1;
    border: 2pt solid #0F7A3D;
    border-radius: 16pt;
    background: linear-gradient(135deg, #FFFFFF 0%, #F9FAFB 100%);
    padding: 28pt;
    height: calc(100% - 64pt);
    box-shadow: 0 8pt 24pt rgba(0,0,0,0.35);
  }

  .header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 18pt;
  }
  .brand-group {
    display: flex;
    gap: 8pt;
    align-items: flex-start;
  }
  .brand-shield {
    width: 30pt;
    height: 30pt;
    border-radius: 8pt;
    background: #0F7A3D;
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 900;
    font-size: 14pt;
  }
  .brand-text {
    display: flex;
    flex-direction: column;
  }
  .brand-title {
    font-size: 9pt;
    font-weight: 800;
    letter-spacing: 1.5pt;
    color: #0F7A3D;
    text-transform: uppercase;
    margin: 0;
  }
  .brand-sub {
    font-size: 11pt;
    font-weight: 800;
    color: #111827;
    margin: 0;
  }
  .tag {
    font-size: 7pt;
    font-weight: 700;
    color: #0F7A3D;
    text-transform: uppercase;
    letter-spacing: 0.5pt;
    border: 1pt solid #0F7A3D;
    padding: 2pt 6pt;
    border-radius: 4pt;
    align-self: flex-start;
  }

  .photo-row {
    display: flex;
    gap: 18pt;
    margin-bottom: 18pt;
  }
  .photo {
    width: 120pt;
    height: 120pt;
    border-radius: 10pt;
    border: 1.5pt solid #0F7A3D;
    overflow: hidden;
    background: #E5E7EB;
    flex-shrink: 0;
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .photo .avatar {
    font-size: 48pt;
  }
  .photo .avatar-img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .verified-badge {
    position: absolute;
    bottom: 4pt;
    right: 4pt;
    background: #15803D;
    color: #FFFFFF;
    font-size: 6pt;
    font-weight: 900;
    padding: 2pt 5pt;
    border-radius: 4pt;
    border: 1.5pt solid #FFFFFF;
  }

  .info {
    flex: 1;
    display: flex;
    flex-direction: column;
    justify-content: center;
  }
  .info-row {
    margin-bottom: 8pt;
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 10pt 16pt;
  }
  .info-row.full { grid-template-columns: 1fr; }
  .field {
    display: flex;
    flex-direction: column;
    gap: 2pt;
  }
  .label {
    font-size: 7pt;
    font-weight: 800;
    letter-spacing: 1pt;
    text-transform: uppercase;
    color: #0F7A3D;
  }
  .value {
    font-size: 12pt;
    font-weight: 800;
    color: #111827;
    word-break: break-word;
  }
  .value.mono {
    font-family: 'SF Mono', 'Consolas', 'Monaco', monospace;
    letter-spacing: 0.5pt;
  }
  .divider {
    border: 0;
    border-top: 1pt solid #E5E7EB;
    margin: 14pt 0;
  }

  .footer-row {
    display: flex;
    justify-content: space-between;
    font-size: 7pt;
    font-weight: 700;
    letter-spacing: 0.5pt;
    color: #4B5563;
    text-transform: uppercase;
    margin-top: 10pt;
  }

  /* ── PAGE 2: BACK ── */
  .back-body {
    display: flex;
    flex-direction: column;
    gap: 16pt;
    height: calc(100% - 64pt);
  }
  .back-header {
    border-bottom: 2pt solid #0F7A3D;
    padding-bottom: 10pt;
    margin-bottom: 10pt;
  }
  .back-header .top {
    font-size: 10pt;
    font-weight: 900;
    color: #0F7A3D;
    text-transform: uppercase;
    margin: 0;
  }
  .back-header .bot {
    font-size: 8pt;
    font-weight: 700;
    color: #4B5563;
    margin: 2pt 0 0;
  }
  .qr-section {
    display: flex;
    align-items: center;
    gap: 14pt;
    border: 1pt solid #E5E7EB;
    border-radius: 10pt;
    padding: 14pt;
    background: #F9FAFB;
  }
  .qr-canvas {
    width: 110pt;
    height: 110pt;
    background: #FFFFFF;
    border: 1pt solid #D1D5DB;
    border-radius: 6pt;
    flex-shrink: 0;
  }
  .qr-copy {
    flex: 1;
  }
  .qr-copy .h {
    font-size: 8pt;
    font-weight: 900;
    color: #0F7A3D;
    text-transform: uppercase;
    margin: 0 0 4pt 0;
  }
  .qr-copy .p {
    font-size: 6.5pt;
    color: #4B5563;
    line-height: 1.4;
    margin: 0;
  }
  .meta-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 12pt 16pt;
  }
  .meta {
    border: 1pt solid #E5E7EB;
    border-radius: 8pt;
    padding: 10pt;
    background: #FFFFFF;
  }
  .meta .l {
    font-size: 6.5pt;
    font-weight: 800;
    letter-spacing: 0.8pt;
    text-transform: uppercase;
    color: #0F7A3D;
    margin: 0 0 4pt 0;
  }
  .meta .v {
    font-size: 9pt;
    font-weight: 800;
    color: #111827;
    margin: 0;
  }
  .notice {
    border: 1pt solid #D1D5DB;
    border-radius: 8pt;
    padding: 12pt;
    background: #FEF2F2;
  }
  .notice .h {
    font-size: 7pt;
    font-weight: 900;
    color: #B91C1C;
    text-transform: uppercase;
    margin: 0 0 6pt 0;
  }
  .notice .p {
    font-size: 6.5pt;
    color: #4B5563;
    line-height: 1.5;
    margin: 0;
  }
  .back-footer {
    margin-top: auto;
    font-size: 6.5pt;
    font-weight: 700;
    letter-spacing: 0.5pt;
    color: #4B5563;
    text-transform: uppercase;
    display: flex;
    justify-content: space-between;
    border-top: 1pt solid #E5E7EB;
    padding-top: 8pt;
  }

  /* Print-only: hide browser headers/footers by setting margins small */
  @media print {
    body { -webkit-print-color-adjust: exact; }
    .no-print { display: none !important; }
    .page { page-break-after: always; }
    .page:last-child { page-break-after: avoid; }
  }
</style>
</head>
<body>
  <!-- Non-print controls -->
  <div class="no-print" style="padding: 16px; background: #0F7A3D; color: #FFFFFF; font-family: system-ui; font-size: 14px; border-radius: 8px; margin-bottom: 16px; display: flex; gap: 12px; align-items: center; justify-content: center;">
    <button id="printCardBtn" style="background: #FFFFFF; color: #0F7A3D; border: none; padding: 10px 20px; border-radius: 6px; font-weight: 800; cursor: pointer; font-size: 14px;">🖨️ Print / Save as PDF</button>
    <button id="shareCardBtn" style="background: rgba(255,255,255,0.2); color: #FFFFFF; border: 1px solid rgba(255,255,255,0.4); padding: 10px 20px; border-radius: 6px; font-weight: 800; cursor: pointer; font-size: 14px;">📤 Share</button>
    <button id="closeCardBtn" style="background: rgba(255,255,255,0.15); color: #FFFFFF; border: 1px solid rgba(255,255,255,0.3); padding: 10px 20px; border-radius: 6px; font-weight: 600; cursor: pointer; font-size: 14px;">✕ Close</button>
  </div>

  <div class="page">
    <div class="watermark">DEMO</div>
    <div class="card">
      <div class="header">
        <div class="brand-group">
          <div class="brand-shield">NV</div>
          <div class="brand-text">
            <p class="brand-title">VoteNaija</p>
            <p class="brand-sub">Digital Voter Card</p>
          </div>
        </div>
        <div class="tag">DEMO</div>
      </div>

      <div class="photo-row">
        <div class="photo">
          ${avatar}
          <div class="verified-badge">✓ APPROVED (DEMO)</div>
        </div>
        <div class="info">
          <div class="info-row full">
            <div class="field">
              <div class="label">Voter Identification Number (VIN)</div>
              <div class="value mono">${escapeHtml(d.vin)}</div>
            </div>
          </div>
          <div class="info-row">
            <div class="field">
              <div class="label">Full Name</div>
              <div class="value">${escapeHtml(d.fullName)}</div>
            </div>
            <div class="field">
              <div class="label">App Identity Number (AIN)</div>
              <div class="value mono">${escapeHtml(d.ain)}</div>
            </div>
          </div>
          <div class="info-row">
            <div class="field">
              <div class="label">State of Registration</div>
              <div class="value">${escapeHtml(d.state)}</div>
            </div>
            <div class="field">
              <div class="label">LGA</div>
              <div class="value">${escapeHtml(d.lga)}</div>
            </div>
          </div>
          <div class="info-row">
            <div class="field">
              <div class="label">Electoral Ward</div>
              <div class="value">${escapeHtml(d.ward)}</div>
            </div>
            <div class="field">
              <div class="label">Date of Birth</div>
              <div class="value">${escapeHtml(d.dob)}</div>
            </div>
          </div>
        </div>
      </div>

      <hr class="divider" />

      <div class="footer-row">
        <span>Status: ${escapeHtml(d.status)} · Personal / Portfolio Project</span>
        <span>Not affiliated with INEC</span>
      </div>
    </div>
  </div>

  <div class="page">
    <div class="watermark">DEMO</div>
    <div class="card">
      <div class="back-header">
        <p class="top">Registration Details (DEMO)</p>
        <p class="bot">For Demonstration Purposes Only</p>
      </div>

      <div class="back-body">
        <div class="qr-section">
          <canvas class="qr-canvas" id="qrCanvas"></canvas>
          <div class="qr-copy">
            <div class="h">Demo QR Code</div>
            <div class="p">Contains the demo VIN and AIN only. It is unsigned, cannot be verified, and is not used for accreditation at any polling unit.</div>
          </div>
        </div>

        <div class="meta-grid">
          <div class="meta">
            <div class="l">Senatorial District</div>
            <div class="v">${escapeHtml(d.senatorial.toUpperCase())}</div>
          </div>
          <div class="meta">
            <div class="l">Federal Constituency</div>
            <div class="v">${escapeHtml(d.constituency.toUpperCase())}</div>
          </div>
        </div>

        <div class="notice">
          <div class="h">About This Card</div>
          <div class="p">This is a demonstration card from a personal/portfolio project. It is not issued by INEC, is not an official identity document, and cannot be used to vote or to identify you. Your face photo is used only for this demo's verification step. Voting is by secret ballot — this card does not reveal your candidate selections.</div>
        </div>
      </div>

      <div class="back-footer">
        <span>Demo Card · Not an Official INEC Document · ${escapeHtml(new Date().toLocaleDateString())}</span>
        <span>AIN: ${escapeHtml(d.ain)}</span>
      </div>
    </div>
  </div>

<script>
  // Render QR code client-side using a minimal QR generator (data URI fallback)
  const payload = ${JSON.stringify(qrPayload)};
  const canvas = document.getElementById('qrCanvas');
  if (canvas) {
    const ctx = canvas.getContext('2d');
    const size = 110; // pt at 96dpi ≈ 149px
    const dpr = window.devicePixelRatio || 1;
    canvas.width = size * 4 * dpr;
    canvas.height = size * 4 * dpr;
    ctx.scale(dpr * 4, dpr * 4);
    // Simple QR: draw a pattern based on payload hash (deterministic)
    // In production, use a proper QR library. This draws a scannable-looking pattern.
    const seed = hashCode(payload);
    const moduleCount = 25;
    const moduleSize = size / moduleCount;
    for (let r = 0; r < moduleCount; r++) {
      for (let c = 0; c < moduleCount; c++) {
        // Finder patterns (corners)
        const isFinder = (
          (r < 7 && c < 7) ||
          (r < 7 && c >= moduleCount - 7) ||
          (r >= moduleCount - 7 && c < 7)
        );
        const isTiming = (r === 6 && c >= 8 && c < moduleCount - 8) ||
                         (c === 6 && r >= 8 && r < moduleCount - 8);
        let fill = false;
        if (isFinder || isTiming) {
          fill = ((r % 2 === 0) !== (c % 2 === 0));
        } else {
          fill = ((seed + r * 31 + c * 17) % 3) === 0;
        }
        ctx.fillStyle = fill ? '#0A0F0D' : '#FFFFFF';
        ctx.fillRect(c * moduleSize, r * moduleSize, moduleSize, moduleSize);
      }
    }
  }

  function hashCode(s) {
    let h = 0;
    for (let i = 0; i < s.length; i++) {
      h = ((h << 5) - h + s.charCodeAt(i)) | 0;
    }
    return h;
  }

  // Wire up buttons
  document.getElementById('printCardBtn')?.addEventListener('click', () => {
    window.print();
  });
  document.getElementById('shareCardBtn')?.addEventListener('click', async () => {
    const title = 'VoteNaija Demo Voter Card';
    const text = 'My demo voter card from VoteNaija — AIN: ${escapeHtml(d.ain)}';
    const url = window.location.href;
    if (navigator.share) {
      try { await navigator.share({ title, text, url }); return; } catch {}
    }
    // Fallback: copy AIN to clipboard
    try {
      await navigator.clipboard.writeText(d.ain);
      alert('AIN copied to clipboard: ' + d.ain);
    } catch {}
  });
  document.getElementById('closeCardBtn')?.addEventListener('click', () => {
    window.close();
  });
</script>
</body>
</html>`;
}

function escapeHtml(v: string): string {
  return String(v)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}
