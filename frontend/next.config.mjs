/** @type {import('next').NextConfig} */
const nextConfig = {
  // Standalone tracing copies only the modules the app actually imports into
  // .next/standalone, so the runtime image ships without node_modules at all.
  output: "standalone",
  experimental: {
    optimizePackageImports: ["clsx"]
  },

  // Explore and Videos folded into the one feed; Messages and Communities
  // folded into the inbox. The old paths still resolve so anything already
  // linked or bookmarked lands somewhere sensible instead of on a 404.
  async redirects() {
    return [
      { source: "/explore", destination: "/home", permanent: false },
      { source: "/videos", destination: "/home?lens=videos", permanent: false },
      { source: "/chat", destination: "/inbox", permanent: false },
      { source: "/communities", destination: "/inbox?tab=communities", permanent: false }
    ];
  }
};

export default nextConfig;
