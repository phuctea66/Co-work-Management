import { Link } from 'react-router-dom';
import { LayoutGrid, LogOut } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, logout } = useAuth();

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white">
      <div className="mx-auto flex h-14 max-w-7xl items-center justify-between px-4 sm:px-6">
        <Link
          to="/boards"
          className="flex items-center gap-2 text-lg font-semibold text-slate-900 transition-colors hover:text-indigo-600"
        >
          <LayoutGrid className="h-5 w-5 text-indigo-600" />
          <span>TaskBoard</span>
        </Link>

        <div className="flex items-center gap-3">
          {user && (
            <span className="text-sm font-medium text-slate-700" data-testid="navbar-user">
              {user.fullName}
            </span>
          )}
          <button
            type="button"
            onClick={logout}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 transition-colors hover:bg-slate-100 hover:text-slate-900"
          >
            <LogOut className="h-4 w-4" />
            <span>Đăng xuất</span>
          </button>
        </div>
      </div>
    </header>
  );
}
