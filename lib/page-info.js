"use strict";

/**
 * What search engines and link previews are told about each page.  The home
 * page, the shop, each product and the contact page may be listed; carts,
 * accounts and the admin dashboard may not.
 */

const BRAND = "Vijay Laxmi Oil & Flour Mill";
const DESCRIPTION =
  "Cold-pressed mustard oil, stone-ground flour and freshly blended spices from Patratu, Jharkhand. Home delivery within 2 km of the mill, free from ₹200, and 5% off from ₹1,000.";

const escape = (text) => text.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

function pageInfo(pathname, products) {
  if (pathname === "/") return { title: `${BRAND}, Patratu`, description: DESCRIPTION };
  if (pathname === "/shop") return { title: `Shop oils, flours and spices · ${BRAND}`, description: DESCRIPTION };
  if (pathname === "/contact") return { title: `Visit the mill · ${BRAND}`, description: DESCRIPTION };
  if (pathname === "/privacy") return { title: `Privacy · ${BRAND}`, description: DESCRIPTION };
  const product = products.find((p) => p.active && pathname === `/products/${encodeURIComponent(p.id)}`);
  if (product) {
    return { title: `${product.name}, ${product.weight} · ${BRAND}`, description: product.description || DESCRIPTION };
  }
  return { title: BRAND, description: DESCRIPTION, hidden: true };
}

/** Puts a page's title, description and address into the built index.html. */
function withPageInfo(html, info, siteUrl, pathname) {
  const address = escape(siteUrl + pathname);
  const title = escape(info.title);
  const description = escape(info.description);
  const tags = info.hidden
    ? '<meta name="robots" content="noindex">'
    : [
        `<link rel="canonical" href="${address}">`,
        `<meta property="og:type" content="website">`,
        `<meta property="og:title" content="${title}">`,
        `<meta property="og:description" content="${description}">`,
        `<meta property="og:url" content="${address}">`,
      ].join("\n    ");
  return html
    .replace(/<title>[\s\S]*?<\/title>/, () => `<title>${title}</title>`)
    .replace(/(<meta name="description" content=")[^"]*(")/, (_, a, b) => a + description + b)
    .replace("</head>", () => `    ${tags}\n  </head>`);
}

function sitemap(siteUrl, products) {
  const paths = ["/", "/shop", "/contact", ...products.filter((p) => p.active).map((p) => `/products/${encodeURIComponent(p.id)}`)];
  const urls = paths.map((p) => `  <url><loc>${escape(siteUrl + p)}</loc></url>`).join("\n");
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls}\n</urlset>\n`;
}

const robots = (siteUrl) => `User-agent: *\nDisallow: /api/\nSitemap: ${siteUrl}/sitemap.xml\n`;

module.exports = { pageInfo, withPageInfo, sitemap, robots };
