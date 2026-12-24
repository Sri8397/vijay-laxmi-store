/** The device's position, or an error carrying the translation key to show. */
export function currentPosition() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return reject("locationUnavailable");
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve({ lat: coords.latitude, lng: coords.longitude, accuracy: coords.accuracy }),
      (e) => reject(e.code === e.PERMISSION_DENIED ? "locationBlocked" : "locationUnavailable"),
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 60000 }
    );
  });
}

/** Area and PIN code near a position, from OpenStreetMap.  Often approximate. */
export async function lookUpArea({ lat, lng }, language) {
  const query = new URLSearchParams({ format: "jsonv2", lat, lon: lng, "accept-language": language });
  const response = await fetch(`https://nominatim.openstreetmap.org/reverse?${query}`, { signal: AbortSignal.timeout(8000) });
  if (!response.ok) throw new Error("lookup failed");
  const { address = {} } = await response.json();
  const road = /^(NH|SH|MDR|ODR)\s*\d/i.test(address.road) ? "" : address.road; // a road number means little
  const parts = [road, address.neighbourhood, address.suburb, address.hamlet, address.village, address.town, address.city];
  return {
    area: [...new Set(parts.filter(Boolean))].slice(0, 3).join(", "),
    pincode: /^\d{6}$/.test(address.postcode) ? address.postcode : "",
  };
}
