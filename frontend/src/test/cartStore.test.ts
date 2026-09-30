import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useCartStore } from '../stores/cartStore';
import { cartService } from '../services/cartService';

vi.mock('../services/cartService',()=>({cartService:{get:vi.fn(),add:vi.fn(),update:vi.fn(),remove:vi.fn(),clear:vi.fn()}}));
const cart={cartId:1,items:[{id:10,ticketTypeId:2,ticketTypeName:'Day Pass',parkName:'Park A',quantity:2,unitPrice:100,lineTotal:200}],subtotal:200,discount:0,total:200};
const response={status:200,message:'Success',data:cart};

describe('server cart store',()=>{
  beforeEach(()=>{vi.clearAllMocks();useCartStore.setState({cartId:null,items:[],subtotal:0,discount:0,total:0,loading:false,error:null});});
  it('hydrates only from GET /cart response',async()=>{vi.mocked(cartService.get).mockResolvedValue(response);await useCartStore.getState().load();expect(useCartStore.getState().items[0].id).toBe(10);expect(useCartStore.getState().getItemCount()).toBe(2);});
  it('uses backend response after a mutation',async()=>{vi.mocked(cartService.add).mockResolvedValue(response);await useCartStore.getState().addItem(2,2);expect(cartService.add).toHaveBeenCalledWith(2,2);expect(useCartStore.getState().total).toBe(200);});
  it('clears role-specific memory without localStorage cart',()=>{useCartStore.setState(cart);useCartStore.getState().resetMemory();expect(useCartStore.getState().items).toEqual([]);expect(Object.keys(localStorage).some(key=>key.includes('cart'))).toBe(false);});
});
