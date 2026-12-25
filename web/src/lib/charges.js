// Delivery fee and discount.  The server works them out the same way (lib/orders.js);
// the numbers are in lib/mill.json.

export function charges(rules, subtotal, method) {
  const fee = method === "delivery" ? (rules.deliveryFees.find((tier) => subtotal < tier.below)?.fee ?? 0) : 0;
  const discount = subtotal >= rules.discount.from ? Math.ceil((subtotal * rules.discount.percent) / 100) : 0;
  return { fee, discount, total: subtotal + fee - discount };
}

// The lines between the items and the total.  Older orders have neither.
export function chargeRows({ fee = 0, discount = 0 }, t, rupees) {
  return [
    ...(discount ? [[t("discount"), `−${rupees(discount)}`]] : []),
    ...(fee ? [[t("deliveryFee"), rupees(fee)]] : []),
  ];
}

// What a little more in the basket would get: first free delivery, then the discount.
export function nudge(rules, subtotal, method) {
  if (charges(rules, subtotal, method).fee) return ["addForFree", rules.deliveryFees.at(-1).below - subtotal];
  return subtotal < rules.discount.from ? ["addForOff", rules.discount.from - subtotal] : null;
}
