import { useRef } from 'react';
import { QRCodeSVG } from 'qrcode.react';

export default function QRCodeModal({ url, onClose }) {
  const svgRef = useRef(null);

  function downloadPNG() {
    if (!svgRef.current) return;
    const svgElement = svgRef.current.querySelector('svg');
    if (!svgElement) return;

    const svgData = new XMLSerializer().serializeToString(svgElement);
    const canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d');
    const img = new Image();

    canvas.width = 512;
    canvas.height = 512;

    img.onload = () => {
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.drawImage(img, 32, 32, 448, 448);
      const pngUrl = canvas.toDataURL('image/png');
      const downloadLink = document.createElement('a');
      downloadLink.href = pngUrl;
      downloadLink.download = 'qrcode.png';
      downloadLink.click();
    };

    img.src = 'data:image/svg+xml;base64,' + btoa(unescape(encodeURIComponent(svgData)));
  }

  return (
    <div className="modal-backdrop" onClick={onClose} role="dialog" aria-modal="true">
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h3>QR Code</h3>
          <button type="button" className="btn-close" onClick={onClose} aria-label="Close modal">×</button>
        </div>
        <div className="qr-container" ref={svgRef}>
          <QRCodeSVG value={url} size={200} level="M" includeMargin={true} />
        </div>
        <p className="qr-url">{url}</p>
        <div className="modal-actions">
          <button type="button" className="btn" onClick={downloadPNG}>
            Download PNG
          </button>
          <button type="button" className="btn-quiet" onClick={onClose}>
            Close
          </button>
        </div>
      </div>
    </div>
  );
}
