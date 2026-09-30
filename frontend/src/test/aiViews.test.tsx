import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ChatPage } from '../pages/chat';
import { CustomerAiChatBubble } from '../components/CustomerAiChatBubble';
import { ForecastResultView } from '../pages/forecast';
import { chatService } from '../services/otherServices';

vi.mock('../services/otherServices',()=>({chatService:{history:vi.fn(),sendMessage:vi.fn(),sendPublicMessage:vi.fn(),streamMessage:vi.fn(),clearHistory:vi.fn()},forecastService:{}}));
beforeEach(()=>{vi.clearAllMocks();vi.mocked(chatService.history).mockResolvedValue({status:200,message:'OK',data:{sessions:[]}});});

describe('AI frontend safety',()=>{
  it('renders chatbot response as text, never raw HTML',async()=>{vi.mocked(chatService.streamMessage).mockImplementation(async(_input,callbacks)=>{callbacks.onToken('<img src=x onerror=alert(1)>');callbacks.onComplete({sessionCode:'CHAT-1',mode:'CUSTOMER',answer:'<img src=x onerror=alert(1)>',grounded:true,fallback:false,model:'qwen3:4b',provider:'spring-ai-ollama',citations:['FAQ:1'],createdAt:new Date().toISOString()});});render(<ChatPage mode="CUSTOMER"/>);const input=screen.getByLabelText('Câu hỏi');await userEvent.type(input,'Giờ mở cửa?');await userEvent.click(screen.getByRole('button',{name:'Gửi'}));await waitFor(()=>expect(screen.getByText('<img src=x onerror=alert(1)>')).toBeInTheDocument());expect(document.querySelector('img')).toBeNull();expect(screen.getByText('FAQ:1')).toBeInTheDocument();});
  it('renders a typed local AI provider error with retry',async()=>{vi.mocked(chatService.streamMessage).mockImplementation(async(_input,callbacks)=>{callbacks.onError({code:'AI_PROVIDER_TIMEOUT',message:'timeout',retryable:true});});render(<ChatPage mode="CUSTOMER"/>);await userEvent.type(screen.getByLabelText('Câu hỏi'),'Giờ mở cửa?');await userEvent.click(screen.getByRole('button',{name:'Gửi'}));expect(await screen.findByText(/Trợ lý phản hồi quá thời gian/)).toBeInTheDocument();expect(screen.getByText(/AI_PROVIDER_TIMEOUT/)).toBeInTheDocument();expect(screen.getByRole('button',{name:/Thử lại/})).toBeInTheDocument();});
  it('shows forecast source and insufficient-data state explicitly',()=>{render(<ForecastResultView result={{forecastCode:'FC-1',forecastType:'VISITOR_DAILY',parkId:1,status:'INSUFFICIENT_DATA',forecastFrom:'2030-01-01',forecastTo:'2030-01-02',predictions:[],recommendations:[],errorCode:'INSUFFICIENT_DATA',errorMessage:'Không đủ dữ liệu',requestedAt:'2030-01-01T00:00:00'}}/>);expect(screen.getByText('Không đủ dữ liệu')).toBeInTheDocument();});
  it('opens, minimizes, reopens and closes the customer bubble',async()=>{render(<CustomerAiChatBubble guest/>);await userEvent.click(screen.getByRole('button',{name:'Mở trợ lý SmartPark'}));expect(screen.getByRole('dialog',{name:'Trợ lý SmartPark'})).toBeInTheDocument();await userEvent.click(screen.getByRole('button',{name:'Thu nhỏ chat'}));expect(screen.queryByRole('dialog',{name:'Trợ lý SmartPark'})).not.toBeInTheDocument();await userEvent.click(screen.getByRole('button',{name:'Mở trợ lý SmartPark'}));await userEvent.click(screen.getByRole('button',{name:'Đóng chat'}));expect(screen.queryByRole('dialog',{name:'Trợ lý SmartPark'})).not.toBeInTheDocument();});
});
