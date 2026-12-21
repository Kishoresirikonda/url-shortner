import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { deleteLink, listLinks } from '../api.js';
import { clicksLabel, expiryLabel } from '../format.js';
import CopyButton from '../CopyButton.jsx';
import QRCodeModal from '../QRCodeModal.jsx';

export default function Dashboard() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [filter, setFilter] = useState('');
  const [selectedQR, setSelectedQR] = useState(null);

  const { data, isPending, error } = useQuery({
    queryKey: ['links', page],
    queryFn: () => listLinks(page),
    placeholderData: keepPreviousData,
  });

  const remove = useMutation({
    mutationFn: deleteLink,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['links'] }),
  });

  // If the last link on a page was deleted, step back one page.
  useEffect(() => {
    if (data && data.items.length === 0 && page > 0) setPage(page - 1);
  }, [data, page]);

  function confirmDelete(code) {
    if (window.confirm(`Delete "${code}"? The short link will stop working.`)) remove.mutate(code);
  }

  if (isPending) return <p className="empty">Loading links...</p>;
  if (error) return <p className="error" role="alert">{error.message}</p>;
  if (data.totalElements === 0) {
    return <p className="empty">No links yet. <Link to="/">Shorten your first link</Link></p>;
  }

  const filteredItems = data.items.filter((l) => {
    if (!filter) return true;
    const term = filter.toLowerCase();
    return l.code.toLowerCase().includes(term) || l.originalUrl.toLowerCase().includes(term);
  });

  return (
    <>
      <h1>All links</h1>
      <div className="dashboard-controls">
        <p className="hint">{data.totalElements.toLocaleString()} total, newest first</p>
        <input
          type="search"
          placeholder="Filter on this page..."
          className="search-input"
          value={filter}
          onChange={(e) => setFilter(e.target.value)}
        />
      </div>

      {filteredItems.length === 0 ? (
        <p className="empty">No links match &quot;{filter}&quot;.</p>
      ) : (
        <ul className="rows">
          {filteredItems.map((l) => (
            <li className="row" key={l.code}>
              <Link to={`/links/${l.code}`} className="code" title={l.code}>{l.code}</Link>
              <span className="dest" title={l.originalUrl}>{l.originalUrl}</span>
              <span className="clicks">{clicksLabel(l.clickCount)}</span>
              <span className="status">{expiryLabel(l)}</span>
              <span className="actions">
                <CopyButton text={l.shortUrl} />
                <button
                  type="button"
                  className="btn-quiet"
                  title="View QR Code"
                  onClick={() => setSelectedQR(l.shortUrl)}
                >
                  QR
                </button>
                <button type="button" className="btn-quiet danger" onClick={() => confirmDelete(l.code)}>
                  Delete
                </button>
              </span>
            </li>
          ))}
        </ul>
      )}

      {data.totalPages > 1 && (
        <nav className="pager" aria-label="Pagination">
          <button type="button" className="btn-quiet" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </button>
          <span>Page {page + 1} of {data.totalPages}</span>
          <button
            type="button" className="btn-quiet"
            disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}
          >
            Next
          </button>
        </nav>
      )}

      {selectedQR && <QRCodeModal url={selectedQR} onClose={() => setSelectedQR(null)} />}
    </>
  );
}
