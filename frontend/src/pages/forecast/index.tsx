import { useEffect, useRef, useState } from 'react';
import { forecastService } from '../../services/otherServices';
import { parkService } from '../../services/parkService';
import { EmptyState, ErrorState, Loading, StatusBadge } from '../../components/common';
import { formatDate } from '../../utils';
import type { ForecastResult, ForecastType, Park } from '../../types';
import toast from 'react-hot-toast';

const TERMINAL = new Set(['COMPLETED','FALLBACK_COMPLETED','FAILED','INSUFFICIENT_DATA','STALE_ANALYTICS_DATA']);

export function ForecastPage(){
  const tomorrow=new Date(Date.now()+86_400_000).toISOString().slice(0,10);const week=new Date(Date.now()+7*86_400_000).toISOString().slice(0,10);
  const[parks,setParks]=useState<Park[]>([]);const[history,setHistory]=useState<ForecastResult[]>([]);const[result,setResult]=useState<ForecastResult|null>(null);const[loading,setLoading]=useState(false);const[error,setError]=useState('');
  const[form,setForm]=useState({parkId:0,forecastType:'VISITOR_DAILY' as ForecastType,forecastFrom:tomorrow,forecastTo:week,historyDays:30});const pollStarted=useRef(0);
  const loadHistory=()=>forecastService.list().then(r=>setHistory(r.data.content)).catch(()=>undefined);
  useEffect(()=>{parkService.getParks(0,100).then(r=>{setParks(r.data.content);setForm(current=>({...current,parkId:r.data.content[0]?.id||0}));}).catch(()=>setError('Không tải được danh sách park.'));void loadHistory();},[]);
  const forecastCode=result?.forecastCode;const forecastStatus=result?.status;
  useEffect(()=>{if(!forecastCode||!forecastStatus||TERMINAL.has(forecastStatus))return;pollStarted.current=Date.now();const timer=window.setInterval(async()=>{if(Date.now()-pollStarted.current>120_000){window.clearInterval(timer);setError('Forecast vẫn đang xử lý; có thể xem lại trong lịch sử.');return;}try{const response=await forecastService.get(forecastCode);setResult(response.data);if(TERMINAL.has(response.data.status)){window.clearInterval(timer);void loadHistory();}}catch{window.clearInterval(timer);setError('Không thể đọc trạng thái forecast.');}},2500);return()=>window.clearInterval(timer);},[forecastCode,forecastStatus]);
  const submit=async(e:React.FormEvent)=>{e.preventDefault();if(loading||!form.parkId)return;setLoading(true);setError('');try{const response=await forecastService.create(form);setResult(response.data);toast.success('Forecast đã được chấp nhận (202).');}catch(exception){setError((exception as {message?:string}).message||'Không thể tạo forecast.');}finally{setLoading(false);}};
  return <div><div className="page-header"><h1>Gemini Forecast</h1><p>Form có cấu trúc; không nhận raw prompt hoặc model tùy chọn.</p></div>
    <form className="card grid grid-3" style={{marginBottom:20}} onSubmit={submit}>
      <div className="form-group"><label className="form-label">Park</label><select className="form-select" value={form.parkId} onChange={e=>setForm({...form,parkId:Number(e.target.value)})}>{parks.map(park=><option value={park.id} key={park.id}>{park.name}</option>)}</select></div>
      <div className="form-group"><label className="form-label">Loại forecast</label><select className="form-select" value={form.forecastType} onChange={e=>setForm({...form,forecastType:e.target.value as ForecastType})}><option value="VISITOR_DAILY">Visitors daily</option><option value="REVENUE_DAILY">Revenue daily</option><option value="TICKET_DEMAND">Ticket demand</option></select></div>
      <div className="form-group"><label className="form-label">History days</label><input className="form-input" type="number" min={14} max={365} value={form.historyDays} onChange={e=>setForm({...form,historyDays:Number(e.target.value)})}/></div>
      <div className="form-group"><label className="form-label">Từ ngày</label><input className="form-input" type="date" min={tomorrow} value={form.forecastFrom} onChange={e=>setForm({...form,forecastFrom:e.target.value})}/></div>
      <div className="form-group"><label className="form-label">Đến ngày</label><input className="form-input" type="date" min={form.forecastFrom} value={form.forecastTo} onChange={e=>setForm({...form,forecastTo:e.target.value})}/></div>
      <button className="btn btn-primary" disabled={loading||!form.parkId} type="submit">{loading?'Đang gửi...':'Tạo forecast'}</button>
    </form>{error&&<ErrorState message={error}/>} {result&&<ForecastResultView result={result}/>}<h2 style={{margin:'24px 0 12px'}}>Lịch sử</h2>{!history.length?<EmptyState title="Chưa có forecast"/>:<div className="card table-container"><table className="table"><thead><tr><th>Mã</th><th>Loại</th><th>Trạng thái</th><th>Nguồn</th><th>Ngày</th></tr></thead><tbody>{history.map(item=><tr key={item.forecastCode} onClick={()=>setResult(item)} style={{cursor:'pointer'}}><td>{item.forecastCode}</td><td>{item.forecastType}</td><td><StatusBadge status={item.status}/></td><td>{item.source||'—'}</td><td>{formatDate(item.requestedAt)}</td></tr>)}</tbody></table></div>}</div>;
}

export function ForecastResultView({result}:{result:ForecastResult}){
  if(['PENDING','PROCESSING'].includes(result.status))return <div className="card"><Loading text={`Forecast ${result.status.toLowerCase()}...`}/></div>;
  if(result.status==='INSUFFICIENT_DATA')return <div className="card"><StatusBadge status={result.status}/><p>{result.errorMessage||'Không đủ dữ liệu lịch sử.'}</p></div>;
  if(result.status==='STALE_ANALYTICS_DATA')return <div className="card"><StatusBadge status={result.status}/><p>{result.errorMessage||'Dữ liệu analytics đã quá cũ để dự báo an toàn.'}</p><p className="text-sm text-muted">Dữ liệu đến: {result.dataThrough||'không rõ'} · Độ trễ: {result.warehouseLagDays??'không rõ'} ngày</p></div>;
  return <div className="card" data-testid="forecast-result"><div className="flex-between"><h2>{result.forecastCode}</h2><StatusBadge status={result.status}/></div><p><strong>Phương pháp:</strong> {result.forecastMethod||'weighted-same-weekday-v1'} · <strong>Diễn giải:</strong> {result.explanationProvider||'Không dùng AI'}</p><p className="text-sm text-muted">Dữ liệu đến {result.dataThrough||'không rõ'} · độ trễ {result.warehouseLagDays??'không rõ'} ngày · {result.qualifyingDayCount??0} ngày đủ điều kiện</p><p style={{margin:'10px 0'}}>{result.summary}</p>
    <div className="table-container"><table className="table"><thead><tr><th>Ngày</th><th>Expected</th><th>Lower</th><th>Upper</th><th>Confidence</th><th>Peak</th><th>Risk</th></tr></thead><tbody>{result.predictions.map(item=><tr key={item.date}><td>{item.date}</td><td>{item.expectedValue}</td><td>{item.lowerBound}</td><td>{item.upperBound}</td><td>{Math.round(item.confidence*100)}%</td><td>{item.peakHours.join(', ')}</td><td>{item.riskLevel}</td></tr>)}</tbody></table></div><ul>{result.recommendations.map(item=><li key={item}>{item}</li>)}</ul></div>;
}
