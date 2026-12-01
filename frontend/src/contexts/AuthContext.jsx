
import React, {
  createContext,
  useContext,
  useState,
  useEffect,
} from 'react';

import { authAPI } from '../services/api';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  // Restore the logged-in user when the application loads
  useEffect(() => {
    try {
      const token = localStorage.getItem('accessToken');
      const storedUser = localStorage.getItem('user');

      if (token && storedUser) {
        setUser(JSON.parse(storedUser));
      } else {
        localStorage.removeItem('accessToken');
        localStorage.removeItem('refreshToken');
        localStorage.removeItem('user');
      }
    } catch (error) {
      console.error('Failed to restore user session:', error);

      localStorage.removeItem('accessToken');
      localStorage.removeItem('refreshToken');
      localStorage.removeItem('user');
    } finally {
      setLoading(false);
    }
  }, []);

  // Login
  const login = async (usernameOrEmail, password) => {
    try {
      const response = await authAPI.login({
        usernameOrEmail: usernameOrEmail.trim(),
        password,
      });

      const data = response.data;

      console.log('Login response fields:', Object.keys(data || {}));

      const { accessToken, refreshToken, user: userData } = data;

      if (!accessToken || !refreshToken || !userData) {
        throw new Error(
          'Login succeeded, but the server returned an unexpected response.'
        );
      }

      localStorage.setItem('accessToken', accessToken);
      localStorage.setItem('refreshToken', refreshToken);
      localStorage.setItem('user', JSON.stringify(userData));

      setUser(userData);

      return userData;
    } catch (error) {
      console.error(
        'Login failed:',
        error.response?.status,
        error.response?.data || error.message
      );

      throw error;
    }
  };

  // Register
  const register = async (username, email, password, fullName) => {
    try {
      const response = await authAPI.register({
        username,
        email,
        password,
        fullName,
      });

      const data = response.data;
      const { accessToken, refreshToken, user: userData } = data;

      if (!accessToken || !refreshToken || !userData) {
        throw new Error(
          'Registration succeeded, but the server returned an unexpected response.'
        );
      }

      localStorage.setItem('accessToken', accessToken);
      localStorage.setItem('refreshToken', refreshToken);
      localStorage.setItem('user', JSON.stringify(userData));

      setUser(userData);

      return userData;
    } catch (error) {
      console.error('Registration failed:', error);
      throw error;
    }
  };

  // Logout
  const logout = async () => {
    try {
      await authAPI.logout();
    } catch (error) {
      console.error('Server logout failed:', error);
    } finally {
      localStorage.removeItem('accessToken');
      localStorage.removeItem('refreshToken');
      localStorage.removeItem('user');

      setUser(null);
    }
  };

  // Role helpers
  const isAdmin = () =>
    user?.roles?.includes('ROLE_ADMIN') ||
    user?.roles?.includes('ADMIN') ||
    false;

  const isDeveloper = () =>
    isAdmin() ||
    user?.roles?.includes('ROLE_DEVELOPER') ||
    user?.roles?.includes('DEVELOPER') ||
    false;

  const isViewer = () =>
    user?.roles?.includes('ROLE_VIEWER') ||
    user?.roles?.includes('VIEWER') ||
    false;

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        login,
        register,
        logout,
        isAdmin,
        isDeveloper,
        isViewer,
        isAuthenticated: !!user,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }

  return context;
};
