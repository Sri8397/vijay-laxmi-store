// The address is saved as one piece of text, a line for each part.
const EMPTY = { house: "", area: "", landmark: "", pincode: "" };

export function parseAddress(saved = "") {
  const lines = saved.split("\n");
  if (lines.length === 4 && /^\d{6}$/.test(lines[3])) {
    const [house, area, landmark, pincode] = lines;
    return { house, area, landmark, pincode };
  }
  // Addresses typed before there were separate fields.
  return { ...EMPTY, area: lines.filter(Boolean).join(", ") };
}

export function joinAddress({ house, area, landmark, pincode }) {
  const lines = [house, area, landmark, pincode].map((part) => part.trim());
  return lines.some(Boolean) ? lines.join("\n") : "";
}

export const showAddress = (saved) => saved.split("\n").filter(Boolean).join(", ");
