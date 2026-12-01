import { createHash } from 'crypto';

/** Chuẩn hóa chuỗi ghi chú (cắt khoảng trắng thừa, chữ thường) để so khớp nhất quán. */
export function normalizeCartNote(note?: string | null): string {
  if (!note) return '';
  return note.trim().replace(/\s+/g, ' ').toLowerCase();
}

/** Loại bỏ trùng lặp và sắp xếp ID tùy chọn tăng dần để thứ tự chọn không sinh dòng giỏ hàng trùng. */
export function canonicalizeOptionIds(optionIds?: string[] | null): string[] {
  if (!optionIds || optionIds.length === 0) return [];
  return Array.from(new Set(optionIds.map((id) => id.trim()).filter(Boolean))).sort();
}

/** Tạo mã băm SHA-256 định danh cấu hình món, giúp tách riêng dòng giỏ hàng khi khác topping hoặc ghi chú. */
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
