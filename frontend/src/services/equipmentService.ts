import { requestJson } from './apiClient';

export type Equipment = {
  id: number;
  name: string;
  company: string;
  cost: number;
  /** Latest repair/maintenance date (`YYYY-MM-DD`), if one has been recorded. */
  lastRepairDate?: string;
};
export type CreateEquipment = Omit<Equipment, 'id' | 'lastRepairDate'>;
const root = '/api/v1/equipment';
function equipment(value: unknown): Equipment {
  if (
    !value ||
    typeof value !== 'object' ||
    !('id' in value) ||
    typeof value.id !== 'number' ||
    !('name' in value) ||
    typeof value.name !== 'string' ||
    !('company' in value) ||
    typeof value.company !== 'string' ||
    !('cost' in value) ||
    (typeof value.cost !== 'number' && typeof value.cost !== 'string') ||
    value.cost === '' ||
    !Number.isFinite(Number(value.cost)) ||
    Number(value.cost) <= 0 ||
    ('lastRepairDate' in value &&
      value.lastRepairDate != null &&
      typeof value.lastRepairDate !== 'string')
  ) {
    throw new Error('Invalid equipment API response. Please try again.');
  }
  return {
    id: value.id,
    name: value.name,
    company: value.company,
    cost: Number(value.cost),
    ...('lastRepairDate' in value && typeof value.lastRepairDate === 'string'
      ? { lastRepairDate: value.lastRepairDate }
      : {}),
  };
}
export const equipmentService = {
  async list(signal?: AbortSignal): Promise<Equipment[]> {
    const data = await requestJson(root, { signal });
    if (!Array.isArray(data)) {
      throw new Error('Invalid equipment API list.');
    }
    return data.map(equipment);
  },
  /**
   * Records the latest repair/maintenance date (Analysis > Equipment reference).
   * @param repairDate `YYYY-MM-DD`
   */
  async updateRepairDate(id: number, repairDate: string): Promise<Equipment> {
    return equipment(
      await requestJson(`${root}/${id}/repair-date`, {
        method: 'PUT',
        body: JSON.stringify({ repairDate }),
      }),
    );
  },
  async create(entry: CreateEquipment): Promise<Equipment> {
    return equipment(
      await requestJson(root, { method: 'POST', body: JSON.stringify(entry) }),
    );
  },
};
