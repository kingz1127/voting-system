const { getDefaultConfig, mergeConfig } = require('@react-native/metro-config');
const path = require('node:path');

/**
 * Metro needs to know about the shared workspace so it can resolve
 * @nv/shared across package boundaries and watch its files.
 */
const workspaceRoot = path.resolve(__dirname, '../..');
const projectRoot = __dirname;

/** @type {import('@react-native/metro-config').MetroConfig} */
const config = {
  projectRoot,
  watchFolders: [workspaceRoot],
  resolver: {
    nodeModulesPaths: [
      path.resolve(projectRoot, 'node_modules'),
      path.resolve(workspaceRoot, 'node_modules'),
    ],
    disableHierarchicalLookup: false,
  },

  resolver: {
  extraNodeModules: {
    url: require.resolve('react-native-url-polyfill'),
    querystring: require.resolve('querystring-es3'),
  },
},

};

module.exports = mergeConfig(getDefaultConfig(projectRoot), config);