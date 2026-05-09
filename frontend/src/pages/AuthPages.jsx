import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { authAPI } from '../services/api';
import { useAuthStore } from '../store';
import toast from 'react-hot-toast';

export function LoginPage() {
  const navigate = useNavigate();
  const { login } = useAuthStore();
  const [form, setForm] = useState({ usernameOrEmail: '', password: '' });
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await authAPI.login(form);
      login(res.data.token, {
        username: res.data.username,
        email: res.data.email,
        playerRating: res.data.playerRating,
      });
      toast.success(`Welcome back, ${res.data.username}!`);
      navigate('/');
    } catch (err) {
      toast.error(err.response?.data?.message || 'Invalid credentials');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-chess-bg flex items-center justify-center p-6">
      <div className="w-full max-w-sm animate-fade-in">
        <div className="text-center mb-10">
          <h1 className="font-display text-5xl text-chess-text mb-2">
            ♔ <span className="text-chess-accent">Chess</span>
          </h1>
          <p className="text-chess-text-dim text-sm font-body">Sign in to play</p>
        </div>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-xs text-chess-text-dim uppercase tracking-widest mb-2">
              Username or Email
            </label>
            <input
              type="text"
              value={form.usernameOrEmail}
              onChange={(e) => setForm({ ...form, usernameOrEmail: e.target.value })}
              className="w-full bg-chess-surface border border-chess-border rounded-xl px-4 py-3
                         text-chess-text text-sm outline-none focus:border-chess-accent
                         transition-colors placeholder:text-chess-text-dim/50"
              placeholder="Enter username or email"
              required
            />
          </div>
          <div>
            <label className="block text-xs text-chess-text-dim uppercase tracking-widest mb-2">
              Password
            </label>
            <input
              type="password"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              className="w-full bg-chess-surface border border-chess-border rounded-xl px-4 py-3
                         text-chess-text text-sm outline-none focus:border-chess-accent
                         transition-colors placeholder:text-chess-text-dim/50"
              placeholder="••••••••"
              required
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full py-3.5 rounded-xl bg-chess-accent text-chess-bg font-display
                       text-lg hover:bg-chess-accent/90 transition-all duration-200
                       hover:shadow-lg hover:shadow-chess-accent/20 disabled:opacity-50 mt-2"
          >
            {loading ? 'Signing in...' : 'Sign In →'}
          </button>
        </form>
        <p className="text-center text-chess-text-dim text-sm mt-6">
          No account?{' '}
          <Link to="/register" className="text-chess-accent hover:underline">Register</Link>
        </p>
      </div>
    </div>
  );
}

export function RegisterPage() {
  const navigate = useNavigate();
  const { login } = useAuthStore();
  const [form, setForm] = useState({ username: '', email: '', password: '' });
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const res = await authAPI.register(form);
      login(res.data.token, {
        username: res.data.username,
        email: res.data.email,
        playerRating: res.data.playerRating,
      });
      toast.success('Welcome to Chess Engine!');
      navigate('/');
    } catch (err) {
      toast.error(err.response?.data?.message || 'Registration failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-chess-bg flex items-center justify-center p-6">
      <div className="w-full max-w-sm animate-fade-in">
        <div className="text-center mb-10">
          <h1 className="font-display text-5xl text-chess-text mb-2">
            ♟ <span className="text-chess-accent">Join</span>
          </h1>
          <p className="text-chess-text-dim text-sm">Create your account</p>
        </div>
        <form onSubmit={handleSubmit} className="space-y-4">
          {[
            { key: 'username', label: 'Username', type: 'text', placeholder: 'preetish' },
            { key: 'email', label: 'Email', type: 'email', placeholder: 'you@example.com' },
            { key: 'password', label: 'Password', type: 'password', placeholder: '6+ characters' },
          ].map(({ key, label, type, placeholder }) => (
            <div key={key}>
              <label className="block text-xs text-chess-text-dim uppercase tracking-widest mb-2">
                {label}
              </label>
              <input
                type={type}
                value={form[key]}
                onChange={(e) => setForm({ ...form, [key]: e.target.value })}
                className="w-full bg-chess-surface border border-chess-border rounded-xl px-4 py-3
                           text-chess-text text-sm outline-none focus:border-chess-accent
                           transition-colors placeholder:text-chess-text-dim/50"
                placeholder={placeholder}
                required
              />
            </div>
          ))}
          <button
            type="submit"
            disabled={loading}
            className="w-full py-3.5 rounded-xl bg-chess-accent text-chess-bg font-display
                       text-lg hover:bg-chess-accent/90 transition-all duration-200
                       hover:shadow-lg hover:shadow-chess-accent/20 disabled:opacity-50 mt-2"
          >
            {loading ? 'Creating account...' : 'Create Account →'}
          </button>
        </form>
        <p className="text-center text-chess-text-dim text-sm mt-6">
          Already have an account?{' '}
          <Link to="/login" className="text-chess-accent hover:underline">Sign In</Link>
        </p>
      </div>
    </div>
  );
}