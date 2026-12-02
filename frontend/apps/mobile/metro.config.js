const { getDefaultConfig } = require('expo/metro-config');
const path = require('node:path');

const projectRoot = __dirname;
const workspaceRoot = path.resolve(projectRoot, '../..');

const config = getDefaultConfig(projectRoot);

// Include the workspace node_modules so @nv/shared resolves.
config.resolver.nodeModulesPaths = [
  path.resolve(projectRoot, 'node_modules'),
  path.resolve(workspaceRoot, 'node_modules'),
];

// Add the workspace root to watchFolders *alongside* Expo's defaults.
// Spreading existing ones keeps the metro-config-preset entries intact.
config.watchFolders = Array.from(
  new Set([...(config.watchFolders ?? []), workspaceRoot]),
);

// Merge, do not replace, the existing extraNodeModules.
config.resolver.extraNodeModules = {
  ...(config.resolver.extraNodeModules ?? {}),
  url: require.resolve('react-native-url-polyfill'),
  querystring: require.resolve('querystring-es3'),
};

module.exports = config;