const dateFmt = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

export const formatDate = (iso) => (iso ? dateFmt.format(new Date(iso)) : '-');

export function expiryLabel(link) {
  if (!link.expiresAt) return 'No expiry';
  return new Date(link.expiresAt) <= new Date() ? 'Expired' : `Expires ${formatDate(link.expiresAt)}`;
}

export const clicksLabel = (n) => `${n.toLocaleString()} ${n === 1 ? 'click' : 'clicks'}`;
