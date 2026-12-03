import { generatePDF } from 'react-native-html-to-pdf';
import QRCode from 'qrcode';
import type { VoterProfileResponse } from '../api/types.registration';

export interface VoterCardPdfResult {
  filePath: string;
  fileName: string;
}

/**
 * Generates a 2-page DEMO voter card PDF (front + back).
 * Not an official document. Not affiliated with INEC.
 *
 * @param photoDataUri optional `data:image/jpeg;base64,...` of the voter's face photo
 */
export async function generateVoterCardPdf(
  p: VoterProfileResponse,
  photoDataUri?: string,
): Promise<VoterCardPdfResult> {
  const vin = p.voterId || 'PENDING';
  const ain = p.appIdentityNumber || '-';
  const fullName = (p.fullName || '-').toUpperCase();
  const state = p.registeredState || '-';
  const lga = p.registeredLga || '-';
  const ward = p.registeredWard || '-';
  const status = p.verificationStatus || 'PENDING';
  const dob = p.dateOfBirth ? formatDob(p.dateOfBirth) : '-';
  const senatorial = p.senatorialDistrict || '-';
  const constituency = p.federalConstituency || '-';

  // Demo card only: unsigned, so it must never be treated as proof of identity.
  const qrPayload = `VOTENAIJA-DEMO|VIN:${vin}|AIN:${ain}`;
  const qrDataUri = await QRCode.toDataURL(qrPayload, {
    errorCorrectionLevel: 'M',
    margin: 1,
    width: 320,
    color: { dark: '#0A0F0D', light: '#FFFFFF' },
  });

  const html = buildHtml({
    vin, ain, fullName, state, lga, ward, status, dob, senatorial, constituency,
    qrDataUri,
    photoDataUri: isSafeImageDataUri(photoDataUri) ? photoDataUri : undefined,
  });

  const fileName = `VoteNaija_DemoCard_${vin.replace(/[^A-Z0-9]/gi, '')}`;
  const out = await generatePDF({
    html,
    fileName,
    base64: false,
    width: 595,
    height: 842,
  });

  if (!out.filePath) throw new Error('PDF generation failed');
  return { filePath: out.filePath, fileName: `${fileName}.pdf` };
}

function formatDob(raw: string): string {
  try {
    const [y, m, d] = raw.split('-');
    const months = ['JAN','FEB','MAR','APR','MAY','JUN','JUL','AUG','SEP','OCT','NOV','DEC'];
    return `${d} ${months[parseInt(m, 10) - 1] || m} ${y}`;
  } catch {
    return raw;
  }
}

/** Escape anything user-controlled before it goes into the HTML template. */
function esc(v: string): string {
  return String(v)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function isSafeImageDataUri(v?: string): v is string {
  return !!v && /^data:image\/(jpeg|png);base64,[A-Za-z0-9+/=]+$/.test(v);
}

function buildHtml(d: {
  vin: string; ain: string; fullName: string; state: string;
  lga: string; ward: string; status: string; dob: string;
  senatorial: string; constituency: string;
  qrDataUri: string; photoDataUri?: string;
}): string {
  const avatar = d.photoDataUri
    ? `<img class="avatar-img" src="${d.photoDataUri}" alt="Voter photo" />`
    : `<div class="avatar">👤</div>`;

  return `<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<style>
  @page { size: A4; margin: 0; }
  * { box-sizing: border-box; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  body { margin: 0; padding: 0; font-family: -apple-system, 'Segoe UI', Roboto, sans-serif; background: #0A0F0D; }

  .page { width: 595pt; height: 842pt; padding: 32pt; page-break-after: always; position: relative; }
  .page:last-child { page-break-after: auto; }

  .card { background: #151D1B; border: 1.5pt solid #008751; border-radius: 16pt; overflow: hidden; }

  .header { background: #008751; padding: 12pt 16pt; display: flex; align-items: center; gap: 10pt; }
  .flag { width: 22pt; height: 28pt; display: flex; }
  .flag .s { flex: 1; }
  .flag .g { background: #008751; }
  .flag .w { background: #FFFFFF; }
  .header .titles { flex: 1; color: #FFFFFF; }
  .header .titles .top { font-size: 8pt; font-weight: 800; letter-spacing: 0.4pt; }
  .header .titles .bot { font-size: 7pt; font-weight: 600; opacity: 0.9; margin-top: 2pt; }
  .chip { background: #232C29; color: #70DB9D; padding: 3pt 6pt; border-radius: 4pt; font-size: 7pt; font-weight: 800; letter-spacing: 0.4pt; }

  .body { padding: 16pt; display: flex; gap: 16pt; }
  .photo { width: 92pt; display: flex; flex-direction: column; align-items: center; gap: 6pt; }
  .avatar { width: 82pt; height: 96pt; background: #232C29; border-radius: 6pt; display: flex; align-items: center; justify-content: center; font-size: 34pt; color: #879489; }
  .avatar-img { width: 82pt; height: 96pt; object-fit: cover; border-radius: 6pt; border: 1pt solid #232C29; }
  .verified { background: rgba(78,222,163,0.15); color: #4EDEA3; border: 1pt solid #4EDEA3; padding: 2pt 6pt; border-radius: 6pt; font-size: 6pt; font-weight: 800; letter-spacing: 0.4pt; }
  .info { flex: 1; display: flex; flex-direction: column; gap: 8pt; }
  .label { font-size: 6pt; font-weight: 800; color: #879489; letter-spacing: 0.4pt; margin-bottom: 1pt; }
  .value { font-size: 10pt; font-weight: 700; color: #DCE4E1; }
  .value.mono { font-family: 'Courier New', monospace; letter-spacing: 0.3pt; }
  .vin { font-size: 13pt; font-weight: 800; color: #70DB9D; font-family: 'Courier New', monospace; }
  .row { display: flex; gap: 10pt; }
  .col { flex: 1; }

  .footer { background: #0A0F0D; padding: 8pt 16pt; display: flex; justify-content: space-between; align-items: center; border-top: 1pt solid rgba(255,255,255,0.08); }
  .footer .left { font-size: 6pt; color: #879489; letter-spacing: 0.4pt; }
  .footer .right { font-size: 6pt; color: #70DB9D; font-weight: 700; letter-spacing: 0.4pt; }

  .back-header { background: #232C29; padding: 12pt 16pt; border-bottom: 1pt solid rgba(255,255,255,0.08); }
  .back-header .top { color: #DCE4E1; font-size: 9pt; font-weight: 800; letter-spacing: 0.4pt; }
  .back-header .bot { color: #70DB9D; font-size: 7pt; font-weight: 700; margin-top: 2pt; }
  .back-body { padding: 16pt; display: flex; flex-direction: column; gap: 12pt; }
  .qr-section { display: flex; gap: 16pt; align-items: center; padding: 12pt; background: #0A0F0D; border: 1pt solid rgba(255,255,255,0.08); border-radius: 8pt; }
  .qr-section img { width: 100pt; height: 100pt; background: #FFFFFF; padding: 4pt; border-radius: 4pt; }
  .qr-copy { flex: 1; display: flex; flex-direction: column; gap: 4pt; }
  .qr-copy .h { font-size: 8pt; font-weight: 800; color: #DCE4E1; letter-spacing: 0.4pt; }
  .qr-copy .p { font-size: 7pt; color: #879489; line-height: 1.4; }

  .notice { padding: 8pt 12pt; background: rgba(233,195,73,0.10); border: 1pt solid rgba(233,195,73,0.30); border-radius: 6pt; }
  .notice .h { font-size: 7pt; font-weight: 800; color: #E9C349; letter-spacing: 0.4pt; margin-bottom: 2pt; }
  .notice .p { font-size: 7pt; color: #BDCABE; line-height: 1.4; }

  .meta-grid { display: flex; gap: 8pt; }
  .meta { flex: 1; padding: 8pt; background: #232C29; border-radius: 6pt; }
  .meta .l { font-size: 6pt; font-weight: 800; color: #879489; letter-spacing: 0.4pt; margin-bottom: 2pt; }
  .meta .v { font-size: 8pt; font-weight: 700; color: #DCE4E1; }

  .watermark { position: absolute; top: 320pt; left: 50%; transform: translateX(-50%) rotate(-20deg); font-size: 60pt; font-weight: 800; color: rgba(112,219,157,0.04); letter-spacing: 4pt; }
</style>
</head>
<body>

<!-- PAGE 1 - FRONT -->
<div class="page">
  <div class="watermark">DEMO</div>
  <div class="card">
    <div class="header">
      <div class="flag">
        <div class="s g"></div>
        <div class="s w"></div>
        <div class="s g"></div>
      </div>
      <div class="titles">
        <div class="top">NIGERIAN POLITICAL VOTING SYSTEM</div>
        <div class="bot">DEMO VOTER CARD · NOT AN OFFICIAL DOCUMENT</div>
      </div>
      <div class="chip">DEMO</div>
    </div>

    <div class="body">
      <div class="photo">
        ${avatar}
        <div class="verified">✓ APPROVED (DEMO)</div>
      </div>
      <div class="info">
        <div>
          <div class="label">VOTER IDENTIFICATION NUMBER (VIN)</div>
          <div class="vin">${esc(d.vin)}</div>
        </div>
        <div>
          <div class="label">FULL NAME</div>
          <div class="value">${esc(d.fullName)}</div>
        </div>
        <div class="row">
          <div class="col">
            <div class="label">STATE OF REGISTRATION</div>
            <div class="value">${esc(d.state)}</div>
          </div>
          <div class="col">
            <div class="label">LGA</div>
            <div class="value">${esc(d.lga)}</div>
          </div>
        </div>
        <div class="row">
          <div class="col">
            <div class="label">ELECTORAL WARD</div>
            <div class="value">${esc(d.ward)}</div>
          </div>
          <div class="col">
            <div class="label">DATE OF BIRTH</div>
            <div class="value">${esc(d.dob)}</div>
          </div>
        </div>
        <div>
          <div class="label">APP IDENTITY NUMBER (AIN)</div>
          <div class="value mono">${esc(d.ain)}</div>
        </div>
      </div>
    </div>

    <div class="footer">
      <div class="left">STATUS: ${esc(d.status)} · PERSONAL / PORTFOLIO PROJECT</div>
      <div class="right">NOT AFFILIATED WITH INEC</div>
    </div>
  </div>
</div>

<!-- PAGE 2 - BACK -->
<div class="page">
  <div class="watermark">DEMO</div>
  <div class="card">
    <div class="back-header">
      <div class="top">REGISTRATION DETAILS (DEMO)</div>
      <div class="bot">FOR DEMONSTRATION PURPOSES ONLY</div>
    </div>

    <div class="back-body">
      <div class="qr-section">
        <img src="${d.qrDataUri}" alt="Demo QR" />
        <div class="qr-copy">
          <div class="h">DEMO QR CODE</div>
          <div class="p">Contains the demo VIN and AIN only. It is unsigned, cannot be verified, and is not used for accreditation at any polling unit.</div>
        </div>
      </div>

      <div class="meta-grid">
        <div class="meta">
          <div class="l">SENATORIAL DISTRICT</div>
          <div class="v">${esc(d.senatorial.toUpperCase())}</div>
        </div>
        <div class="meta">
          <div class="l">FEDERAL CONSTITUENCY</div>
          <div class="v">${esc(d.constituency.toUpperCase())}</div>
        </div>
      </div>

      <div class="notice">
        <div class="h">ABOUT THIS CARD</div>
        <div class="p">This is a demonstration card from a personal/portfolio project. It is not issued by INEC, is not an official identity document, and cannot be used to vote or to identify you. Your face photo is used only for this demo's verification step. Voting is by secret ballot - this card does not reveal your candidate selections.</div>
      </div>
    </div>

    <div class="footer">
      <div class="left">DEMO CARD · NOT AN OFFICIAL INEC DOCUMENT · ${esc(new Date().toLocaleDateString())}</div>
      <div class="right">AIN: ${esc(d.ain)}</div>
    </div>
  </div>
</div>

</body>
</html>`;
}