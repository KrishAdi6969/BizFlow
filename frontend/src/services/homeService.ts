export type HomeSummary = {
  companyName: string;
  unreadAlertsCount: number;
  activeModules: string[];
};

const SIMULATED_DELAY_MS = 600;

export const homeService = {
  /**
   * Retrieves dashboard summary metrics and active module availability.
   */
  fetchSummary: async (): Promise<HomeSummary> => {
    // Simulated network delay until backend endpoint is integrated
    await new Promise<void>(resolve => setTimeout(resolve, SIMULATED_DELAY_MS));

    return {
      companyName: 'BizFlow Enterprise',
      unreadAlertsCount: 1,
      activeModules: ['Inventory', 'Analysis', 'Audit', 'Expenses'],
    };
  },
};
