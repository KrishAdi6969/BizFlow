import { useNavigation } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';

/**
 * Route parameter list for BizFlow's Root Navigator.
 *
 * Defines all navigable routes and the parameters accepted by each screen.
 * Type-safety is enforced across `navigation.navigate(...)`.
 *
 * HOW TEAMMATES CAN ADD NEW SCREENS:
 * 1. Add screen name and param types to `RootStackParamList`:
 *    ```ts
 *    export type RootStackParamList = {
 *      // ...existing routes
 *      InventoryList: undefined;
 *      InventoryItemDetail: { itemId: string };
 *      ExpenseEntry: { inventoryItemId?: string };
 *      AuditUpload: undefined;
 *      ProcurementAnalysis: undefined;
 *    };
 *    ```
 * 2. Register the screen in `RootNavigator.tsx` inside the `<Stack.Navigator>`.
 * 3. Navigate with full type safety:
 *    ```tsx
 *    const navigation = useAppNavigation();
 *    navigation.navigate('InventoryItemDetail', { itemId: 'item-123' });
 *    ```
 */
export type RootStackParamList = {
  Login: undefined;
  SignUp: undefined;
  ResetPassword: undefined;
  /** `email` is carried over from ResetPassword so the user doesn't retype it. */
  NewPassword: { email: string };
  Home: undefined;
  Profile: undefined;
  Settings: undefined;
  NotificationHistory: undefined;
  Analysis: undefined;
  ProcurementSpending: undefined;
  StockConsumption: undefined;
  SupplierComparison: undefined;
  ExportReport: undefined;
  Anomalies: undefined;
  Forecast: undefined;
  EquipmentReference: undefined;
  Audit: undefined;
  AuditUpload: undefined;
  AuditManualEntry: undefined;
  AuditReportDetails: { reportId: string };
  Equipment: undefined;
  /** `previewDenied` forces the access denied view until role-based login exists. */
  Expenses: { previewDenied?: boolean } | undefined;
  AddInventoryExpense: undefined;
  EditExpense: {
    id: string;
    name: string;
    date: string;
  } & (
    | { category: 'Inventory'; quantity: number; unitCost: number }
    | { category: 'Maintenance'; amount: number; description: string }
    | { category: 'Others'; amount: number }
  );
  AddMaintenanceExpense: undefined;
  ExpenseHistory: undefined;
  InventoryList: undefined;
  Categories: undefined;
  ItemDetail: { itemId: number };
  AddEditItem: { itemId?: number } | undefined;
  ReceiveStock: { itemId: number; itemName: string; sku: string | null; unit: string };
  RemoveStock: {
    itemId: number;
    itemName: string;
    sku: string | null;
    unit: string;
    available: number;
  };
  AdjustStock: { itemId: number; itemName: string; sku: string | null; unit: string; current: number };
  /** Without an item, shows history for the whole business. */
  InventoryHistory: { itemId: number; itemName: string; sku: string | null; unit: string } | undefined;
};

/**
 * Strongly-typed navigation hook for BizFlow screens.
 * Wraps React Navigation's `useNavigation()` with `RootStackParamList`.
 */
export const useAppNavigation = () =>
  useNavigation<NativeStackNavigationProp<RootStackParamList>>();
