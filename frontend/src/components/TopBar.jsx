import LocalizedText from './LocalizedText';
import React, {useEffect,useState} from 'react';
import api from '../api/client';
import {navConfig} from './Sidebar';
import { Bell, LogOut, Menu } from 'lucide-react';
import { Link } from 'react-router-dom';
import Brand from './Brand';
import LanguageSelector from './LanguageSelector';
import ProfileAvatar from './ProfileAvatar';
import { useAuth } from '../state/AuthContext';

export default function TopBar({ title, subtitle }) {
  const { user, logout } = useAuth();
  const [menu,setMenu]=useState(false),[unread,setUnread]=useState(0);
  useEffect(()=>{let active=true;const refresh=()=>api.get('/notifications/unread-count').then(r=>{if(active)setUnread(r.data.unread);}).catch(()=>{});refresh();window.addEventListener('focus',refresh);window.addEventListener('arogya:notifications',refresh);return()=>{active=false;window.removeEventListener('focus',refresh);window.removeEventListener('arogya:notifications',refresh);};},[user?.id]);
  const hour = new Date().getHours();
  const greeting = hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening';

  return (
    <header className="rounded-lg border border-slate-200 bg-white px-4 py-3 shadow-card">
      <div className="flex items-center justify-between gap-4">
        <div className="flex min-w-0 items-center gap-3">
          <div className="lg:hidden">
            <Brand compact />
          </div>
          <div className="min-w-0">
            <p className="text-xs font-semibold text-brand-700">
              {greeting}, {user?.name?.split(' ')[0] || 'there'}
            </p>
            <h1 className="truncate font-display text-xl font-semibold text-slate-950"><LocalizedText text={title} /></h1>
            {subtitle && <p className="hidden text-sm text-slate-600 sm:block"><LocalizedText text={subtitle} /></p>}
          </div>
        </div>

        <div className="flex items-center gap-2">
          <div className="hidden sm:block">
            <LanguageSelector compact />
          </div>
          <Link
            to="/notifications"
            title="Notifications"
            aria-label="Notifications"
            className="relative flex h-10 w-10 items-center justify-center rounded-md border border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
          >
            <Bell size={18} />
            {unread>0 && <span className="absolute -right-1 -top-1 rounded-full bg-brand-700 px-1.5 text-xs text-white">{unread>99?'99+':unread}</span>}
          </Link>
          <Link to="/profile" className="hidden items-center gap-2 rounded-md border border-slate-200 bg-white px-2 py-1.5 sm:flex">
            <ProfileAvatar name={user?.name} role={user?.role} size="sm" />
            <span className="max-w-28 truncate text-sm font-semibold text-slate-800">{user?.name}</span>
          </Link>
          <button
            type="button"
            onClick={logout}
            title="Logout"
            aria-label="Logout"
            className="hidden h-10 w-10 items-center justify-center rounded-md bg-slate-900 text-white hover:bg-slate-800 sm:flex"
          >
            <LogOut size={18} />
          </button>
          <button type="button" aria-label="Open navigation" aria-expanded={menu} aria-controls="mobile-navigation" onClick={()=>setMenu(!menu)} className="flex h-11 w-11 items-center justify-center rounded-md border border-slate-200 text-slate-600 lg:hidden">
            <Menu size={18} />
          </button>
        </div>
      </div>
      {menu && <nav id="mobile-navigation" aria-label="Mobile navigation" className="mt-4 grid grid-cols-2 gap-2 border-t pt-3 lg:hidden">{(navConfig[user?.role]||[]).map(item=><Link key={item.to} to={item.to} onClick={()=>setMenu(false)} className="rounded border p-3 text-sm font-semibold"><LocalizedText text={item.label} /></Link>)}<LanguageSelector/><button onClick={logout} className="rounded bg-slate-900 p-3 text-white"><LocalizedText text="Logout" /></button></nav>}
    </header>
  );
}
