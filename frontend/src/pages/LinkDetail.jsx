import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { deleteLink, getLink } from '../api.js';
import { clicksLabel, expiryLabel, formatDate } from '../format.js';
import CopyButton from '../CopyButton.jsx';
import QRCodeModal from '../QRCodeModal.jsx';

export default function LinkDetail() {
  const { code } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [showQR, setShowQR] = useState(false);

  const { data: link, isPending, error } = useQuery({
    queryKey: ['link', code],
    queryFn: () => getLink(code),
    refetchInterval: 15_000, // keeps the click count fresh
  });

  const remove = useMutation({
    mutationFn: () => deleteLink(code),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['links'] });
      navigate('/links');
    },
  });

  if (isPending) return <p className="empty">Loading link...</p>;
  if (error) {
    return (
      <p className="error" role="alert">
        {error.status === 404 ? `No link with the code "${code}".` : error.message}{' '}
        <Link to="/links">Back to all links</Link>
      </p>
    );
  }

  return (
    <>
      <Link to="/links" className="back">← All links</Link>
      <a className="short" href={link.shortUrl} target="_blank" rel="noreferrer">{link.shortUrl}</a>
      <div className="actions">
        <CopyButton text={link.shortUrl} label="Copy link" />
        <button type="button" className="btn-secondary" onClick={() => setShowQR(true)}>
          QR Code
        </button>
        <button
          type="button" className="btn-quiet danger" disabled={remove.isPending}
          onClick={() => window.confirm(`Delete "${code}"? The short link will stop working.`) && remove.mutate()}
        >
          Delete link
        </button>
      </div>
      {remove.error && <p className="error" role="alert">{remove.error.message}</p>}

      <dl className="facts">
        <dt>Goes to</dt>
        <dd><a href={link.originalUrl} target="_blank" rel="noreferrer">{link.originalUrl}</a></dd>
        <dt>Clicks</dt>
        <dd>{clicksLabel(link.clickCount)}</dd>
        <dt>Created</dt>
        <dd>{formatDate(link.createdAt)}</dd>
        <dt>Expiry</dt>
        <dd>{expiryLabel(link)}</dd>
      </dl>

      {showQR && <QRCodeModal url={link.shortUrl} onClose={() => setShowQR(false)} />}
    </>
  );
}
