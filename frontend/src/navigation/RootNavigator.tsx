import { EquipmentScreen } from '../screens/equipment/EquipmentScreen';
import { AddMaintenanceExpenseScreen } from '../screens/expenses/AddMaintenanceExpenseScreen';
import { ExpensesProvider } from '../context/ExpensesContext';
import { AddInventoryExpenseScreen } from '../screens/expenses/AddInventoryExpenseScreen';
import { EditExpenseScreen } from '../screens/expenses/EditExpenseScreen';
import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { useAuth } from '../context/AuthContext';
import { LoginScreen } from '../screens/auth/LoginScreen';
import { NewPasswordScreen } from '../screens/auth/NewPasswordScreen';
import { ResetPasswordScreen } from '../screens/auth/ResetPasswordScreen';
import { SignUpScreen } from '../screens/auth/SignUpScreen';
import { HomeScreen } from '../screens/home/HomeScreen';
import { ProfileScreen } from '../screens/profile/ProfileScreen';
import { SettingsScreen } from '../screens/settings/SettingsScreen';
import { NotificationHistoryScreen } from '../screens/settings/NotificationHistoryScreen';
import { AnalysisScreen } from '../screens/analysis/AnalysisScreen';
import { ProcurementSpendingScreen } from '../screens/analysis/ProcurementSpendingScreen';
import { StockConsumptionScreen } from '../screens/analysis/StockConsumptionScreen';
import { SupplierComparisonScreen } from '../screens/analysis/SupplierComparisonScreen';
import { ExportReportScreen } from '../screens/analysis/ExportReportScreen';
import { AnomaliesScreen } from '../screens/analysis/AnomaliesScreen';
import { ForecastScreen } from '../screens/analysis/ForecastScreen';
import { EquipmentReferenceScreen } from '../screens/analysis/EquipmentReferenceScreen';
import { AuditScreen } from '../screens/audit/AuditScreen';
import { AuditReportsProvider } from '../screens/audit/AuditReports';
import { AuditUploadScreen } from '../screens/audit/AuditUploadScreen';
import { AuditManualEntryScreen } from '../screens/audit/AuditManualEntryScreen';
import { AuditReportDetailsScreen } from '../screens/audit/AuditReportDetailsScreen';
import { ExpensesScreen } from '../screens/expenses/ExpensesScreen';
import { ExpenseHistoryScreen } from '../screens/expenses/ExpenseHistoryScreen';
import { RootStackParamList } from './routes';
import { InventoryList } from '../screens/Inventory/InventoryList';
import { Categories } from '../screens/Inventory/Categories';
import { InventoryItemDetail } from '../screens/Inventory/InventoryItemDetail';
import { AddEditItem } from '../screens/Inventory/AddEditItem';
import { ReceiveStock } from '../screens/Inventory/ReceiveStock';
import { RemoveStock } from '../screens/Inventory/RemoveStock';
import { AdjustStock } from '../screens/Inventory/AdjustStock';
import { InventoryHistory } from '../screens/Inventory/InventoryHistory';

const Stack = createNativeStackNavigator<RootStackParamList>();

/**
 * Root Stack Navigator for BizFlow.
 *
 * Implements the standard React Navigation "Auth Flow" pattern:
 * - When `isSignedIn === false`: Only authentication screens (Login, Sign-Up, Forgot Password)
 *   are mounted in the tree.
 * - When `isSignedIn === true`: Auth screens are unmounted and the application screens
 *   (Home Dashboard, and subsequent module screens like Inventory, Expenses, Audit, Analytics)
 *   are rendered.
 *
 * This prevents users from pressing the hardware or system "Back" button to return to
 * the login screen after successfully logging in.
 *
 * HOW TEAMMATES CAN ADD MODULE SCREENS:
 * Place new application screens under the `isSignedIn ?` branch:
 * ```tsx
 * {isSignedIn ? (
 *   <>
 *     <Stack.Screen name="Home" component={HomeScreen} />
 *     <Stack.Screen name="Inventory" component={InventoryScreen} />
 *     <Stack.Screen name="Expenses" component={ExpensesScreen} />
 *     <Stack.Screen name="AddInventoryExpense" component={AddInventoryExpenseScreen} />
 *     <Stack.Screen name="Audit" component={AuditScreen} />
 *     <Stack.Screen name="Analysis" component={AnalysisScreen} />
 *   </>
 * ) : ( ...auth screens )}
 * ```
 */
export function RootNavigator() {
  const { isSignedIn } = useAuth();

  return (
    <ExpensesProvider key={isSignedIn ? 'signed-in' : 'signed-out'}>
      <AuditReportsProvider>
        <NavigationContainer>
          <Stack.Navigator screenOptions={{ headerShown: false }}>
            {isSignedIn ? (
              <>
                <Stack.Screen name="Home" component={HomeScreen} />
                <Stack.Screen name="Profile" component={ProfileScreen} />
                <Stack.Screen name="Settings" component={SettingsScreen} />
                <Stack.Screen
                  name="NotificationHistory"
                  component={NotificationHistoryScreen}
                />
                <Stack.Screen name="Analysis" component={AnalysisScreen} />
                              <Stack.Screen
                name="ProcurementSpending"
                component={ProcurementSpendingScreen}
              />
                <Stack.Screen name="StockConsumption" component={StockConsumptionScreen} />
                <Stack.Screen name="SupplierComparison" component={SupplierComparisonScreen} />
                <Stack.Screen name="ExportReport" component={ExportReportScreen} />
                <Stack.Screen name="Anomalies" component={AnomaliesScreen} />
                <Stack.Screen name="Forecast" component={ForecastScreen} />
                <Stack.Screen
                  name="EquipmentReference"
                  component={EquipmentReferenceScreen}
                />

                <Stack.Screen name="Audit" component={AuditScreen} />
                <Stack.Screen name="AuditUpload" component={AuditUploadScreen} />
                <Stack.Screen name="AuditManualEntry" component={AuditManualEntryScreen} />
                <Stack.Screen name="AuditReportDetails" component={AuditReportDetailsScreen} />
                <Stack.Screen name="Equipment" component={EquipmentScreen} />
                <Stack.Screen name="Expenses" component={ExpensesScreen} />
                <Stack.Screen
                  name="ExpenseHistory"
                  component={ExpenseHistoryScreen}
                />
                <Stack.Screen
                  name="AddMaintenanceExpense"
                  component={AddMaintenanceExpenseScreen}
                />
                <Stack.Screen
                  name="AddInventoryExpense"
                  component={AddInventoryExpenseScreen}
                />
                <Stack.Screen
                  name="EditExpense"
                  component={EditExpenseScreen}
                />

                <Stack.Screen name="InventoryList" component={InventoryList} />
                <Stack.Screen name="Categories" component={Categories} />
                <Stack.Screen name="ItemDetail" component={InventoryItemDetail} />
                <Stack.Screen name="AddEditItem" component={AddEditItem} />
                <Stack.Screen name="ReceiveStock" component={ReceiveStock} />
                <Stack.Screen name="RemoveStock" component={RemoveStock} />
                <Stack.Screen name="AdjustStock" component={AdjustStock} />
                <Stack.Screen name="InventoryHistory" component={InventoryHistory} />
              </>
            ) : (
              <>
                <Stack.Screen name="Login" component={LoginScreen} />
                <Stack.Screen name="SignUp" component={SignUpScreen} />
                <Stack.Screen
                  name="ResetPassword"
                  component={ResetPasswordScreen}
                />
                <Stack.Screen name="NewPassword" component={NewPasswordScreen} />
              </>
            )}
          </Stack.Navigator>
        </NavigationContainer>
      </AuditReportsProvider>
    </ExpensesProvider>
  );
}
