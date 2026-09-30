import { AxiosError, type AxiosResponse } from 'axios';
import { describe, expect, it } from 'vitest';
import { createIdempotencyKey, normalizeError } from '../services/apiClient';
import { resolveRole } from '../stores/authStore';
import { getDefaultRouteByRole } from '../utils/auth';
import { shouldPollPayment } from '../utils/payment';

const user=(code:string)=>({id:1,username:'actor',email:'actor@invalid.test',status:'ACTIVE',roles:[{id:1,code,name:code}]});

describe('frontend contracts',()=>{
  it('maps backend conflict errors without exposing stack traces',()=>{
    const response={status:409,data:{message:'Số lượng vé còn lại không đủ.'}} as AxiosResponse;
    expect(normalizeError(new AxiosError('request failed','ERR',undefined,undefined,response))).toMatchObject({status:409,message:'Số lượng vé còn lại không đủ.'});
  });
  it('creates unique checkout idempotency keys',()=>expect(createIdempotencyKey()).not.toBe(createIdempotencyKey()));
  it('derives role only from server role DTO',()=>{expect(resolveRole(user('ROLE_ADMIN'))).toBe('ADMIN');expect(resolveRole(user('STAFF'))).toBe('EMPLOYEE');expect(resolveRole(user('CUSTOMER'))).toBe('CUSTOMER');});
  it('redirects roles to isolated portals',()=>{expect(getDefaultRouteByRole('ADMIN')).toBe('/admin');expect(getDefaultRouteByRole('EMPLOYEE')).toBe('/employee');expect(getDefaultRouteByRole('CUSTOMER')).toBe('/');});
  it('stops payment polling on terminal state and timeout',()=>{expect(shouldPollPayment('PENDING',0,1000)).toBe(true);expect(shouldPollPayment('SUCCESS',0,1000)).toBe(false);expect(shouldPollPayment('PENDING',0,300001)).toBe(false);});
});
