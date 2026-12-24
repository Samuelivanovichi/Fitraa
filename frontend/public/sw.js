const STATIC_CACHE = "fitraa-static-v6";
const MEDIA_CACHE = "fitraa-media-v5";
const MAX_MEDIA_CACHE_ENTRIES = 60;
const MAX_STATIC_CACHE_ENTRIES = 45;
const MAX_CACHEABLE_BYTES = 3 * 1024 * 1024; // 3 MB ceiling to protect low-storage phones
const PRECACHE_URLS = [
  "/offline.html",
  "/manifest.webmanifest",
  "/favicon.svg",
  "/icons/icon-192.png",
  "/icons/icon-512.png",
];

async function trimCache(cacheName, maxEntries) {
  try {
    const cache = await caches.open(cacheName);
    const keys = await cache.keys();
    if (keys.length > maxEntries) {
      const overflow = keys.length - maxEntries;
      await Promise.all(keys.slice(0, overflow).map((k) => cache.delete(k)));
    }
  } catch {
    // Ignore storage quota cleanup errors on constrained devices
  }
}

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(STATIC_CACHE)
      .then((cache) => cache.addAll(PRECACHE_URLS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  const validCaches = new Set([STATIC_CACHE, MEDIA_CACHE]);
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => !validCaches.has(key))
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

async function staleWhileRevalidateSafe(request, cacheName, maxEntries) {
  const cache = await caches.open(cacheName);
  const cached = await cache.match(request);

  const networkPromise = fetch(request)
    .then((response) => {
      // NEVER cache opaque (status 0), error, or oversized responses
      const contentLen = Number.parseInt(
        response?.headers?.get("content-length") || "0",
        10
      );
      const withinSize = !contentLen || contentLen <= MAX_CACHEABLE_BYTES;
      const canCache =
        response &&
        response.ok &&
        response.status === 200 &&
        withinSize &&
        (response.type === "basic" || response.type === "cors");
      if (canCache) {
        void cache
          .put(request, response.clone())
          .then(() => trimCache(cacheName, maxEntries))
          .catch(() => {});
      }
      return response;
    })
    .catch(() => null);

  if (cached && cached.ok && cached.status === 200) {
    return cached;
  }

  const fresh = await networkPromise;
  if (fresh) {
    return fresh;
  }

  return new Response("Recurso indisponível offline.", {
    status: 503,
    statusText: "Service Unavailable",
  });
}

self.addEventListener("message", (event) => {
  if (event.data && event.data.type === "SKIP_WAITING") {
    self.skipWaiting();
  }
});

self.addEventListener("fetch", (event) => {
  const { request } = event;

  // Never intercept non-GET requests (mutations, auth, uploads, etc.)
  if (request.method !== "GET") {
    return;
  }

  const url = new URL(request.url);
  if (url.protocol !== "http:" && url.protocol !== "https:") {
    return;
  }

  // Security & live updates: NEVER cache API requests or app-version checks
  if (url.pathname.startsWith("/api/") || url.pathname === "/app-version") {
    return;
  }

  // Same-origin exercise media (capped LRU cache to keep phone storage tiny)
  if (
    url.origin === self.location.origin &&
    url.pathname.startsWith("/media/exercises/")
  ) {
    event.respondWith(
      staleWhileRevalidateSafe(request, MEDIA_CACHE, MAX_MEDIA_CACHE_ENTRIES)
    );
    return;
  }

  // Only handle remaining requests for same-origin
  if (url.origin !== self.location.origin) {
    return;
  }

  // Network-first for page navigations with offline fallback
  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request).catch(async () => {
        const cache = await caches.open(STATIC_CACHE);
        const offlinePage = await cache.match("/offline.html");
        return (
          offlinePage ||
          new Response("Sem conexão com a rede.", {
            status: 503,
            headers: { "Content-Type": "text/plain; charset=utf-8" },
          })
        );
      })
    );
    return;
  }

  // Stale-while-revalidate for static assets & icons
  if (
    url.pathname.startsWith("/_next/static/") ||
    url.pathname.startsWith("/icons/") ||
    url.pathname === "/favicon.svg" ||
    url.pathname === "/manifest.webmanifest"
  ) {
    event.respondWith(
      staleWhileRevalidateSafe(request, STATIC_CACHE, MAX_STATIC_CACHE_ENTRIES)
    );
  }
});
