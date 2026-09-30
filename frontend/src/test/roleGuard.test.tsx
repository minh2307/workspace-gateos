import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import { RoleGuard } from '../layouts';
import { useAuthStore } from '../stores/authStore';

describe('role guard',()=>{
  beforeEach(()=>useAuthStore.setState({user:null,isAuthenticated:false,isHydrated:true}));
  it('renders only for the authorized role',()=>{useAuthStore.setState({user:{id:1,fullName:'Admin',email:'a@b.test',role:'ADMIN'},isAuthenticated:true});render(<MemoryRouter><RoleGuard role="ADMIN"><span>Admin data</span></RoleGuard></MemoryRouter>);expect(screen.getByText('Admin data')).toBeInTheDocument();});
  it('sends a customer away from an admin route',()=>{useAuthStore.setState({user:{id:2,fullName:'Customer',email:'c@b.test',role:'CUSTOMER'},isAuthenticated:true});render(<MemoryRouter initialEntries={['/admin']}><Routes><Route path="/admin" element={<RoleGuard role="ADMIN"><span>Secret admin</span></RoleGuard>}/><Route path="/403" element={<span>Access denied</span>}/></Routes></MemoryRouter>);expect(screen.getByText('Access denied')).toBeInTheDocument();expect(screen.queryByText('Secret admin')).not.toBeInTheDocument();});
});
