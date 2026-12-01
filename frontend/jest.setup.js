/* eslint-env jest */
jest.setTimeout(20000);

require('react-native-safe-area-context/jest/mock');

// babel.config.js skips react-native-dotenv under Jest, so every `@env` import resolves
// here. Keep these keys in sync with src/types/env.d.ts.
jest.mock(
  '@env',
  () => ({
    BIZ_URL: 'http://localhost:9090',
    GOOGLE_WEB_CLIENT_ID: '',
    GOOGLE_IOS_CLIENT_ID: '',
  }),
  { virtual: true },
);

jest.mock('@react-native-async-storage/async-storage', () => {
  const store = new Map();
  const mockStorage = {
    getItem: jest.fn(async key => store.get(key) ?? null),
    setItem: jest.fn(async (key, value) => {
      store.set(key, String(value));
    }),
    removeItem: jest.fn(async key => {
      store.delete(key);
    }),
    multiGet: jest.fn(async keys => keys.map(k => [k, store.get(k) ?? null])),
    multiSet: jest.fn(async entries => {
      entries.forEach(([k, v]) => store.set(k, String(v)));
    }),
    multiRemove: jest.fn(async keys => {
      keys.forEach(k => store.delete(k));
    }),
    clear: jest.fn(async () => {
      store.clear();
    }),
    getAllKeys: jest.fn(async () => Array.from(store.keys())),
  };
  return {
    __esModule: true,
    default: mockStorage,
    ...mockStorage,
  };
});

jest.mock('lucide-react-native', () => {
  const React = require('react');
  const { View } = require('react-native');
  return new Proxy(
    {},
    {
      get: (_target, prop) => {
        if (prop === '__esModule') return true;
        const IconComponent = (props) =>
          React.createElement(View, {
            testID: `lucide-icon-${String(prop)}`,
            ...props,
          });
        IconComponent.displayName = String(prop);
        return IconComponent;
      },
    },
  );
});
