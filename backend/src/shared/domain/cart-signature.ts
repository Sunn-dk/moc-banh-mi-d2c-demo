import { createHash } from 'crypto';

/**
 * Normalizes a customer item note so semantically identical notes match
 * while distinct notes (e.g. "không hành" vs "nhiều hành") produce distinct signatures.
 */
export function normalizeCartNote(note?: string | null): string {
  if (!note) return '';
  return note.trim().replace(/\s+/g, ' ').toLowerCase();
}

/**
 * Deduplicates and sorts selected modifier option IDs so option selection order
 * does not create duplicate cart lines.
 */
export function canonicalizeOptionIds(optionIds?: string[] | null): string[] {
  if (!optionIds || optionIds.length === 0) return [];
  return Array.from(new Set(optionIds.map((id) => id.trim()).filter(Boolean))).sort();
}

/**
 * Generates deterministic SHA-256 signature for a cart line item.
 * Guarantees that 1 bowl "không hành" and 1 bowl "nhiều hành" ALWAYS split into 2 cart lines.
 */
export function buildCartConfigHash(
  menuItemId: string,
  selectedOptionIds?: string[] | null,
  note?: string | null,
): string {
  const canonicalOptions = canonicalizeOptionIds(selectedOptionIds).join(',');
  const normalizedNote = normalizeCartNote(note);
  const raw = `${menuItemId.trim()}|${canonicalOptions}|${normalizedNote}`;
  return createHash('sha256').update(raw, 'utf8').digest('hex');
}
