import type { components } from '../api/inventory';

type Schemas = components['schemas'];

export type ProductResponse = Schemas['ProductResponse'];
export type CreateProductRequest = Schemas['CreateProductRequest'];
export type UpdateStockRequest = Schemas['UpdateStockRequest'];
