import { create } from 'zustand';
import type { Cart, CartItem } from '../types';
import { cartService } from '../services/cartService';

const emptyCart: Cart = { cartId: null, items: [], subtotal: 0, discount: 0, total: 0 };

interface CartState extends Cart {
  loading: boolean;
  error: string | null;
  load: () => Promise<void>;
  addItem: (ticketTypeId: number, quantity: number) => Promise<void>;
  updateQuantity: (id: number, quantity: number) => Promise<void>;
  removeItem: (id: number) => Promise<void>;
  clearCart: () => Promise<void>;
  resetMemory: () => void;
  getItemCount: () => number;
}

function message(error: unknown): string {
  return (error as { message?: string })?.message || 'Không thể cập nhật giỏ hàng.';
}

export const useCartStore = create<CartState>((set, get) => ({
  ...emptyCart,
  loading: false,
  error: null,
  load: async () => {
    set({ loading: true, error: null });
    try { set({ ...(await cartService.get()).data, loading: false }); }
    catch (error) { set({ ...emptyCart, loading: false, error: message(error) }); throw error; }
  },
  addItem: async (ticketTypeId, quantity) => {
    set({ loading: true, error: null });
    try { set({ ...(await cartService.add(ticketTypeId, quantity)).data, loading: false }); }
    catch (error) { set({ loading: false, error: message(error) }); throw error; }
  },
  updateQuantity: async (id, quantity) => {
    if (quantity < 1 || quantity > 10) return;
    set({ loading: true, error: null });
    try { set({ ...(await cartService.update(id, quantity)).data, loading: false }); }
    catch (error) { set({ loading: false, error: message(error) }); throw error; }
  },
  removeItem: async id => {
    set({ loading: true, error: null });
    try { set({ ...(await cartService.remove(id)).data, loading: false }); }
    catch (error) { set({ loading: false, error: message(error) }); throw error; }
  },
  clearCart: async () => {
    set({ loading: true, error: null });
    try { set({ ...(await cartService.clear()).data, loading: false }); }
    catch (error) { set({ loading: false, error: message(error) }); throw error; }
  },
  resetMemory: () => set({ ...emptyCart, loading: false, error: null }),
  getItemCount: () => get().items.reduce((sum: number, item: CartItem) => sum + item.quantity, 0),
}));
