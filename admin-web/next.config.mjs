/** @type {import('next').NextConfig} */
const nextConfig = {
  experimental: {
    workerThreads: false,
    cpus: 1,
  },
  async rewrites() {
    return [
      {
        source: '/api/:path*',
        destination: 'http://localhost:4000/api/:path*',
      },
      {
        source: '/cdn/:path*',
        destination: 'http://localhost:4000/cdn/:path*',
      },
    ];
  },
};

export default nextConfig;
