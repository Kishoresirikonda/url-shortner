import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { createLink } from '../api.js';
import CopyButton from '../CopyButton.jsx';
import QRCodeModal from '../QRCodeModal.jsx';

export default function Home() {
  const queryClient = useQueryClient();
  const [url, setUrl] = useState('');
  const [alias, setAlias] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [showQR, setShowQR] = useState(false);

  const { mutate, data: link, error, isPending } = useMutation({
    mutationFn: createLink,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['links'] }),
  });

  function submit(e) {
    e.preventDefault();
    mutate({
      url: url.trim(),
      alias: alias.trim() || undefined,
      expiresAt: expiresAt ? new Date(expiresAt).toISOString() : undefined,
    });
  }

  return (
    <>
      <h1>Paste a long link.<br />Get a short one.</h1>

      <form onSubmit={submit} className="shorten">
        <label htmlFor="url">Link to shorten</label>
        <div className="row-input">
          <input
            id="url" type="url" required placeholder="https://example.com/a/very/long/address"
            value={url} onChange={(e) => setUrl(e.target.value)}
          />
          <button type="submit" className="btn" disabled={isPending}>
            {isPending ? 'Shortening...' : 'Shorten'}
          </button>
        </div>

        <details>
          <summary>Custom alias or expiry</summary>
          <div className="options">
            <div>
              <label htmlFor="alias">Alias</label>
              <input id="alias" placeholder="my-link" value={alias} onChange={(e) => setAlias(e.target.value)} />
            </div>
            <div>
              <label htmlFor="expires">Expires</label>
              <input id="expires" type="datetime-local" value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} />
            </div>
          </div>
        </details>
      </form>

      {error && (
        <div className="error" role="alert">
          <p>{error.message}</p>
          {error.fieldErrors && (
            <ul>{Object.entries(error.fieldErrors).map(([field, msg]) => <li key={field}>{msg}</li>)}</ul>
          )}
        </div>
      )}

      {link && (
        <section className="result" aria-live="polite">
          <p className="hint">Your short link</p>
          <a className="short" href={link.shortUrl} target="_blank" rel="noreferrer">{link.shortUrl}</a>
          <div className="actions">
            <CopyButton text={link.shortUrl} label="Copy link" />
            <button type="button" className="btn-secondary" onClick={() => setShowQR(true)}>
              View QR Code
            </button>
            <Link to={`/links/${link.code}`}>View stats</Link>
          </div>
          {showQR && <QRCodeModal url={link.shortUrl} onClose={() => setShowQR(false)} />}
        </section>
      )}
    </>
  );
}
