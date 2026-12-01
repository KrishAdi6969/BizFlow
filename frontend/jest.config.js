module.exports = {
  preset: '@react-native/jest-preset',
  setupFiles: [
    './jest.setup.js',
    '<rootDir>/node_modules/@react-native-google-signin/google-signin/jest/build/jest/setup.js',
  ],
  testTimeout: 20000,
  transformIgnorePatterns: [
    'node_modules/(?!((jest-)?react-native|@react-native(-community)?|@react-navigation|@react-native-google-signin|react-native-screens)/)',
  ],
};
