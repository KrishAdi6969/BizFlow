module.exports = {
  preset: '@react-native/jest-preset',
  setupFiles: [
    './jest.setup.js',
    '<rootDir>/node_modules/@react-native-google-signin/google-signin/jest/build/jest/setup.js',
  ],
  testTimeout: 20000,
  // One worker per CPU core starves suites on a cold cache (first run, CI): each compiles React
  // Native at the same time and tests hit the 20s timeout. Half the cores is stable and faster.
  maxWorkers: '50%',
  // Report coverage for all app code (`npx jest --coverage`), not only files a test imports
  collectCoverageFrom: ['src/**/*.{ts,tsx}', '!src/**/__tests__/**', '!src/types/**'],
  transformIgnorePatterns: [
    'node_modules/(?!((jest-)?react-native|@react-native(-community)?|@react-navigation|@react-native-google-signin|react-native-screens)/)',
  ],
};
