import { Link, NavLink, Route, Routes } from 'react-router-dom';
import Home from './pages/Home.jsx';
import Dashboard from './pages/Dashboard.jsx';
import LinkDetail from './pages/LinkDetail.jsx';

export default function App() {
  return (
    <>
      <header className="bar">
        <Link to="/" className="mark">snip</Link>
        <nav>
          <NavLink to="/" end>Shorten</NavLink>
          <NavLink to="/links">All links</NavLink>
        </nav>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/links" element={<Dashboard />} />
          <Route path="/links/:code" element={<LinkDetail />} />
          <Route
            path="*"
            element={<p className="empty">Page not found. <Link to="/">Shorten a link</Link></p>}
          />
        </Routes>
      </main>
    </>
  );
}
