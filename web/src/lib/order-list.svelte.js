// Orders as a list: those still on the way kept apart from the rest, under the date they were placed.
import { lang } from "./i18n.svelte.js";

const PAGE = 10;
const onTheWay = (o) => o.status !== "delivered" && o.status !== "cancelled";
const day = (value) => {
  const options = { weekday: "short", day: "numeric", month: "short", timeZone: "Asia/Kolkata" };
  if (new Date(value).getFullYear() !== new Date().getFullYear()) options.year = "numeric";
  return new Date(value).toLocaleDateString(lang.hi ? "hi-IN" : "en-IN", options);
};

/**
 * `orders` returns them newest first, or null while they load.  Call this while a
 * component is being set up, so the chosen tab outlives a look at one order.
 */
export function orderList(orders) {
  let picked = $state(null);
  let limit = $state(PAGE);
  const groups = $derived({
    activeOrders: orders()?.filter(onTheWay) ?? [],
    pastOrders: orders()?.filter((o) => !onTheWay(o)) ?? [],
  });
  const tab = $derived(picked ?? (groups.activeOrders.length ? "activeOrders" : "pastOrders"));
  const dates = $derived.by(() => {
    const out = [];
    for (const order of groups[tab].slice(0, limit)) {
      const date = day(order.created);
      if (out.at(-1)?.date !== date) out.push({ date, orders: [] });
      out.at(-1).orders.push(order);
    }
    return out;
  });

  return {
    get groups() {
      return groups;
    },
    get tab() {
      return tab;
    },
    get dates() {
      return dates;
    },
    get hasMore() {
      return groups[tab].length > limit;
    },
    show(name) {
      picked = name;
      limit = PAGE;
    },
    more() {
      limit += PAGE;
    },
  };
}
