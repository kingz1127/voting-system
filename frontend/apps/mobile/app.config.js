module.exports = ({ config }) => ({
  ...config,
  extra: {
    ...config.extra,
    apiBaseUrl: process.env.API_BASE_URL,
    wsBaseUrl: process.env.WS_BASE_URL,
  },
});