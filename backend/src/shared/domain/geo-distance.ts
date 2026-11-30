/**
 * Computes Haversine distance in kilometers with an urban road routing factor (1.28x)
 * to closely match actual Ho Chi Minh City delivery distances from AhaMove/Lalamove.
 */
export function calculateRoadDistanceKm(
  lat1: number,
  lng1: number,
  lat2: number,
  lng2: number,
): number {
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const R = 6371; // Earth radius in km
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) *
      Math.cos(toRad(lat2)) *
      Math.sin(dLng / 2) *
      Math.sin(dLng / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  const straightKm = R * c;
  const roadKm = Math.max(0.5, straightKm * 1.28);
  return Math.round(roadKm * 10) / 10;
}

/**
 * Estimates realistic Vietnam on-demand motorbike delivery fee (VNĐ)
 * matching AhaMove SGN-BIKE / Lalamove Motorcycle tiers:
 * - First 2 km: baseFee (15.000đ / 16.000đ)
 * - Each additional km: +5.000đ / +5.500đ rounded to nearest 1.000đ
 */
export function calculateEstimatedDeliveryFee(
  distanceKm: number,
  provider: 'SIMULATOR' | 'AHAMOVE' | 'LALAMOVE',
): { shippingFee: number; estimatedDurationMin: number } {
  const baseFee = provider === 'LALAMOVE' ? 16000 : 15000;
  const perExtraKm = provider === 'LALAMOVE' ? 5500 : 5000;
  const extraKm = Math.max(0, distanceKm - 2);
  const rawFee = baseFee + extraKm * perExtraKm;
  const shippingFee = Math.round(rawFee / 1000) * 1000;
  const estimatedDurationMin = Math.max(12, Math.round(10 + distanceKm * 3.5));
  return { shippingFee, estimatedDurationMin };
}
