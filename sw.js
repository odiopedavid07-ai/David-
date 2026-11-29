const CACHE_NAME = "odiope-offline-v2";
const BUNDLED_ASSETS = [
  "./",
  "./index.html",
  "./manifest.json",
  "./assets/ic_app_logo.jpg",
  "./assets/img_hero_banner.jpg",
  "./assets/img_splash_bg.jpg",
  "./assets/img_offline_pack.jpg",
  "./assets/odiope_3d_cube_art.png",
  "./assets/odiope_brand_icon_hd.png",
  "./assets/odiope_cyber_vault_4k.png",
  "./assets/odiope_midnight_oled_wallpaper.png",
  "./assets/odiope_offline_dev_handbook.md",
  "./assets/odiope_offline_starter_kit.zip"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(BUNDLED_ASSETS)).catch(() => {})
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  event.respondWith(
    caches.match(event.request).then((cached) => cached || fetch(event.request))
  );
});
