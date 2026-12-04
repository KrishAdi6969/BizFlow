module.exports = api => {
  // Under Jest (NODE_ENV=test) leave `@env` imports alone so they resolve to the mock in
  // jest.setup.js. Otherwise react-native-dotenv inlines whatever .env the machine happens
  // to have at compile time, and Jest's transform cache does not notice when it changes, so
  // the same tests can pass on one machine and fail on another (e.g. "GOOGLE_WEB_CLIENT_ID
  // is not defined").
  const isTest = api.env('test');

  return {
    presets: ['module:@react-native/babel-preset'],
    plugins: isTest
      ? []
      : [
          [
            'module:react-native-dotenv',
            {
              moduleName: '@env',
              path: process.env.ENVFILE || '.env',
              safe: false,
              allowUndefined: true,
            },
          ],
        ],
  };
};
