// Offline play (spec 9.6 S01, platform track P4): every file the game has loaded once is served from the
// cache of this build; the page itself is asked from the network first, so a new build is picked up.
"use strict";
var CACHE = "stepholm-@BUILD_HASH@";

self.addEventListener("install", function (event) {
  self.skipWaiting();
  // On the first visit the page arrived before this worker existed.
  event.waitUntil(caches.open(CACHE).then(function (cache) { return cache.addAll(["./", "manifest.webmanifest", "icon.svg", "favicon.ico"]); }));
});

self.addEventListener("activate", function (event) {
  event.waitUntil(caches.keys().then(function (names) {
    return Promise.all(names.filter(function (n) { return n.indexOf("stepholm-") === 0 && n !== CACHE; })
      .map(function (n) { return caches.delete(n); }));
  }).then(function () { return self.clients.claim(); }));
});

async function fromNetwork(request, key) {
  var response = await fetch(request);
  if (response.status === 200) {
    var cache = await caches.open(CACHE);
    // A full disk must not stop the game: it only loses its offline copy.
    cache.put(key, response.clone()).catch(function () {});
  }
  return response;
}

self.addEventListener("fetch", function (event) {
  var request = event.request;
  if (request.method !== "GET" || request.headers.has("range") || new URL(request.url).origin !== self.location.origin) {
    return;
  }
  if (request.mode === "navigate") {
    event.respondWith(fromNetwork(request, "./").catch(function () { return caches.match("./"); }));
    return;
  }
  event.respondWith(caches.open(CACHE).then(function (cache) { return cache.match(request.url); })
    .then(function (hit) { return hit || fromNetwork(request, request.url); }));
});
