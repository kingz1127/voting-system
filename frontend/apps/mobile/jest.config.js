module.exports = {
  preset: 'react-native',
  setupFilesAfterEnv: ['@testing-library/react-native/extend-expect'],
  transformIgnorePatterns: [
    'node_modules/(?!(?:' +
      'react-native' +
      '|@react-native' +
      '|@react-native-community' +
      '|react-native-keychain' +
      '|react-native-reanimated' +
      '|react-native-safe-area-context' +
      '|react-native-screens' +
      '|react-native-vector-icons' +
      '|@react-navigation' +
      '|react-redux' +
      '|@reduxjs' +
      '|redux' +
      '|immer' +
      '|reselect' +
      '|@tanstack' +
      '|@stomp' +
      '|sockjs-client' +
      '|@nv' +
      ')/)',
  ],
  moduleNameMapper: {
    '^@nv/shared$': '<rootDir>/../../shared',
  },
};