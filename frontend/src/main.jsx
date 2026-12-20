import React, { useEffect, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

const API = 'http://localhost:8080/api';

function App() {
  const [auth, setAuth] = useState(() => {
    try {
      const saved = JSON.parse(sessionStorage.getItem('auth') || 'null');
      if (saved && (!saved.expiresAt || saved.expiresAt > Date.now())) {
        return saved;
      }
      sessionStorage.removeItem('auth');
    } catch {
      sessionStorage.removeItem('auth');
    }
    return null;
  });
  const [view, setView] = useState(auth ? 'movies' : 'login');
  const [movies, setMovies] = useState([]);
  const [selectedMovie, setSelectedMovie] = useState(null);
  const [shows, setShows] = useState([]);
  const [selectedShow, setSelectedShow] = useState(null);
  const [seats, setSeats] = useState([]);
  const [chosenSeats, setChosenSeats] = useState([]);
  const [history, setHistory] = useState([]);
  const [message, setMessage] = useState('');
  const [loadingMovies, setLoadingMovies] = useState(true);
  const [search, setSearch] = useState('');
  const [genre, setGenre] = useState('All');
  const [chatOpen, setChatOpen] = useState(false);
  const [chatInput, setChatInput] = useState('');
  const [chatMessages, setChatMessages] = useState([]);
  const [chatLoading, setChatLoading] = useState(false);
  const [paymentModal, setPaymentModal] = useState(null);
  const [paymentProcessing, setPaymentProcessing] = useState(false);
  const [paymentError, setPaymentError] = useState('');
  const [bookingResult, setBookingResult] = useState(null);
  const bookingInProgress = useRef(false);
  const [chatSuggestions, setChatSuggestions] = useState([
    'List movies',
    'List theatres',
    'Show my bookings'
  ]);

  useEffect(() => {
    fetch(`${API}/movies`)
      .then(response => {
        if (!response.ok) throw new Error('Unable to load movies');
        return response.json();
      })
      .then(setMovies)
      .catch(() => setMessage('Unable to connect to backend'))
      .finally(() => setLoadingMovies(false));
  }, []);

  useEffect(() => {
    if (!auth) return;
    const expiresAt = Number(auth.expiresAt);
    if (!expiresAt) return;

    const checkExpiry = () => {
      if (Date.now() >= expiresAt) {
        setAuth(null);
        sessionStorage.removeItem('auth');
        setView('login');
        setChatOpen(false);
        setChatMessages([]);
        setMessage('Your session has expired. Please log in again.');
      }
    };

    checkExpiry();
    const timer = window.setInterval(checkExpiry, 30_000);
    return () => window.clearInterval(timer);
  }, [auth]);

  useEffect(() => {
    if (!bookingResult) return;
    const timer = window.setTimeout(() => setBookingResult(null), 5000);
    return () => window.clearTimeout(timer);
  }, [bookingResult]);

  const saveAuth = value => {
    setAuth(value);
    sessionStorage.setItem('auth', JSON.stringify(value));
  };

  const logout = () => {
    setAuth(null);
    sessionStorage.removeItem('auth');
    setView('login');
    setChatOpen(false);
    setChatMessages([]);
  };

  const openChat = async () => {
    setChatOpen(current => !current);
    if (!chatOpen && chatMessages.length === 0) {
      try {
        const response = await fetch(`${API}/chat/history`, {
          headers: { Authorization: `Bearer ${auth.token}` }
        });
        if (response.ok) {
          const history = await response.json();
          setChatMessages(history.map(item => ({
            sender: item.sender,
            message: item.message
          })));
        }
      } catch {
        // The welcome message remains available even when history cannot be loaded.
      }
    }
  };

  const sendChat = async text => {
    const question = (text ?? chatInput).trim();
    if (!question || chatLoading) return;
    setChatInput('');
    setChatMessages(current => [...current, { sender: 'USER', message: question }]);
    setChatLoading(true);
    try {
      const response = await fetch(`${API}/chat`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${auth.token}`
        },
        body: JSON.stringify({ message: question })
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || 'Unable to answer');
      setChatMessages(current => [...current, {
        sender: 'ASSISTANT',
        message: data.answer
      }]);
      setChatSuggestions(data.suggestions || []);
    } catch (error) {
      setChatMessages(current => [...current, {
        sender: 'ASSISTANT',
        message: error.message || 'The assistant could not answer that question.'
      }]);
    } finally {
      setChatLoading(false);
    }
  };

  const clearChat = async () => {
    try {
      await fetch(`${API}/chat/history`, {
        method: 'DELETE',
        headers: { Authorization: `Bearer ${auth.token}` }
      });
    } finally {
      setChatMessages([]);
      setChatSuggestions(['List movies', 'List theatres', 'Show my bookings']);
    }
  };

  const openMovie = async movie => {
    setSelectedMovie(movie);
    setSelectedShow(null);
    setSeats([]);
    setChosenSeats([]);
    try {
      const response = await fetch(`${API}/movies/${movie.id}/shows`);
      if (!response.ok) throw new Error('Unable to load shows');
      setShows(await response.json());
      setView('booking');
    } catch {
      setMessage('Unable to load shows');
    }
  };

  const openShow = async show => {
    setSelectedShow(show);
    const response = await fetch(`${API}/shows/${show.id}/seats`);
    setSeats(await response.json());
    setChosenSeats([]);
  };

  const toggleSeat = seat => {
    if (seat.booked) return;
    setChosenSeats(current => {
      if (current.includes(seat.seatNumber)) return current.filter(value => value !== seat.seatNumber);
      if (current.length >= 4) {
        setMessage('You can select up to 4 seats');
        return current;
      }
      return [...current, seat.seatNumber];
    });
  };

  const getPaymentAmount = () => seats
    .filter(seat => chosenSeats.includes(seat.seatNumber))
    .reduce((total, seat) => {
      const priceKey = `${seat.category.toLowerCase()}Price`;
      return total + Number(selectedMovie?.[priceKey] || 0);
    }, 0);

  const formatCurrency = amount => new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2
  }).format(amount);

  const openPayment = paymentMethod => {
    if (chosenSeats.length === 0) {
      setMessage('Select at least one seat');
      return;
    }
    setPaymentError('');
    setPaymentModal({
      method: paymentMethod,
      amount: getPaymentAmount()
    });
  };

  const checkout = async paymentMethod => {
    if (!selectedShow || chosenSeats.length === 0) {
      setPaymentError('Select at least one seat');
      return;
    }
    try {
      const response = await fetch(`${API}/bookings`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${auth.token}`
        },
        body: JSON.stringify({
          showTimeId: selectedShow.id,
          seatNumbers: chosenSeats,
          paymentMethod
        })
      });
      const data = await response.json();
      if (!response.ok) {
        setPaymentError(data.detail || data.message || 'Booking failed');
        return;
      }
      setPaymentModal(null);
      setBookingResult(data);
      setChosenSeats([]);
      const seatsResponse = await fetch(`${API}/shows/${selectedShow.id}/seats`);
      setSeats(await seatsResponse.json());
    } catch {
      setPaymentError('Unable to complete payment. Please try again.');
    }
  };

  const confirmPayment = async () => {
    if (!paymentModal || bookingInProgress.current) return;
    bookingInProgress.current = true;
    setPaymentProcessing(true);
    setPaymentError('');
    await new Promise(resolve => window.setTimeout(resolve, 900));
    await checkout(paymentModal.method);
    bookingInProgress.current = false;
    setPaymentProcessing(false);
  };

  const loadHistory = async () => {
    try {
      const response = await fetch(`${API}/bookings`, {
        headers: { Authorization: `Bearer ${auth.token}` }
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || 'Unable to load booking history');
      setHistory(data);
      setView('history');
    } catch (error) {
      setMessage(error.message || 'Unable to load booking history');
      setView('movies');
    }
  };

  if (!auth) {
    return <Auth view={view} setView={setView} saveAuth={saveAuth} />;
  }

  const categories = ['BALCONY', 'PREMIUM', 'NORMAL'];
  const genres = ['All', ...new Set(movies.map(movie => movie.genre).filter(Boolean))];
  const visibleMovies = movies.filter(movie => {
    const matchesSearch = movie.title.toLowerCase().includes(search.trim().toLowerCase());
    const matchesGenre = genre === 'All' || movie.genre === genre;
    return matchesSearch && matchesGenre;
  });

  return (
    <div>
      <header className="topbar">
        <button className="brand" onClick={() => setView('movies')}>Reserve<span>MyTicket</span></button>
        <nav aria-label="Main navigation">
          <button className={view === 'movies' || view === 'booking' ? 'active' : ''} onClick={() => setView('movies')}>
            <span className="nav-icon" aria-hidden="true">⌂</span>
            <span>Movies</span>
          </button>
          <button className={view === 'history' ? 'active' : ''} onClick={loadHistory}>
            <span className="nav-icon" aria-hidden="true">▣</span>
            <span>My Bookings</span>
          </button>
          <div className="profile-menu">
            <div className="avatar" aria-hidden="true">{auth.username.charAt(0).toUpperCase()}</div>
            <div className="profile-copy">
              <span>Welcome</span>
              <strong>{auth.username}</strong>
            </div>
            <button className="logout" onClick={logout} title="Logout" aria-label="Logout">
              <span aria-hidden="true">↪</span>
              <span className="logout-text">Logout</span>
            </button>
          </div>
        </nav>
      </header>

      {message && <div className="notice">{message}<button onClick={() => setMessage('')}>×</button></div>}

      {paymentModal && (
        <div className="modal-backdrop" role="presentation" onMouseDown={event => {
          if (event.target === event.currentTarget && !paymentProcessing) setPaymentModal(null);
        }}>
          <section className="payment-modal" role="dialog" aria-modal="true" aria-labelledby="payment-title">
            <button
              className="modal-close"
              type="button"
              onClick={() => setPaymentModal(null)}
              disabled={paymentProcessing}
              aria-label="Close payment">
              ×
            </button>
            <span className="modal-kicker">Confirm payment</span>
            <h2 id="payment-title">{paymentModal.method.replaceAll('_', ' ')}</h2>

            <div className="payment-summary">
              <div>
                <span>Movie</span>
                <strong>{selectedMovie?.title}</strong>
              </div>
              <div>
                <span>Show</span>
                <strong>{selectedShow?.theatre?.name}</strong>
              </div>
              <div>
                <span>Seats</span>
                <strong>{chosenSeats.join(', ')}</strong>
              </div>
              <div className="payment-total">
                <span>Amount payable</span>
                <strong>{formatCurrency(paymentModal.amount)}</strong>
              </div>
            </div>

            {paymentError && <p className="payment-error" role="alert">{paymentError}</p>}

            <div className="payment-modal-actions">
              <button
                className="secondary-button"
                type="button"
                onClick={() => setPaymentModal(null)}
                disabled={paymentProcessing}>
                Cancel
              </button>
              <button
                className="pay-button"
                type="button"
                onClick={confirmPayment}
                disabled={paymentProcessing}>
                {paymentProcessing
                  ? 'Processing payment...'
                  : `Pay ${formatCurrency(paymentModal.amount)}`}
              </button>
            </div>
            <p className="demo-payment-note">Demo payment — no real money will be charged.</p>
          </section>
        </div>
      )}

      {bookingResult && (
        <div className="modal-backdrop">
          <section className="success-modal" role="dialog" aria-modal="true" aria-labelledby="success-title">
            <div className="success-icon" aria-hidden="true">✓</div>
            <span className="modal-kicker">Booking confirmed</span>
            <h2 id="success-title">Payment successful</h2>
            <p>Your seats are booked. Booking #{bookingResult.bookingId}</p>
            <strong>{formatCurrency(bookingResult.totalAmount)}</strong>
            <div className="success-actions">
              <button type="button" onClick={() => setBookingResult(null)}>Close</button>
              <button type="button" className="primary" onClick={() => {
                setBookingResult(null);
                loadHistory();
              }}>View booking</button>
            </div>
          </section>
        </div>
      )}

      {view === 'movies' && (
        <main className="page">
          <section className="hero">
            <div className="hero-copy">
              <p>Now showing</p>
              <h1>Find your next<br />movie experience</h1>
              <button onClick={() => document.getElementById('movie-list')?.scrollIntoView({ behavior: 'smooth' })}>
                Explore movies
              </button>
            </div>
          </section>

          <div className="movie-toolbar" id="movie-list">
            <div>
              <span className="eyebrow">Movies</span>
              <h2>Now showing</h2>
            </div>
            <div className="movie-controls">
              <label className="search-box">
                <span aria-hidden="true">⌕</span>
                <input
                  type="search"
                  placeholder="Search movies"
                  value={search}
                  onChange={event => setSearch(event.target.value)}
                  aria-label="Search movies"
                />
              </label>
              <label className="genre-filter">
                <span className="sr-only">Filter by genre</span>
                <select value={genre} onChange={event => setGenre(event.target.value)}>
                  {genres.map(item => <option key={item} value={item}>{item}</option>)}
                </select>
              </label>
            </div>
          </div>

          <div className="movie-grid" aria-live="polite">
            {loadingMovies && [1, 2, 3, 4, 5, 6, 7, 8].map(item => (
              <div className="movie-card skeleton-card" key={item} aria-hidden="true">
                <div className="skeleton poster-skeleton" />
                <div className="movie-info">
                  <div className="skeleton line-short" />
                  <div className="skeleton line-title" />
                  <div className="skeleton line-short" />
                  <div className="skeleton button-skeleton" />
                </div>
              </div>
            ))}
            {!loadingMovies && visibleMovies.map(movie => (
              <article
                className="movie-card"
                key={movie.id}
                onClick={() => openMovie(movie)}
                tabIndex="0"
                onKeyDown={event => event.key === 'Enter' && openMovie(movie)}
              >
                <div className="poster-wrap">
                  <img src={movie.poster} alt={`${movie.title} poster`} />
                  <span className="duration-badge">{movie.durationHours} hrs</span>
                </div>
                <div className="movie-info">
                  <span className="genre-label">{movie.genre}</span>
                  <h2>{movie.title}</h2>
                  <p>Now booking</p>
                  <button onClick={event => {
                    event.stopPropagation();
                    openMovie(movie);
                  }}>View shows <span aria-hidden="true">→</span></button>
                </div>
              </article>
            ))}
            {!loadingMovies && visibleMovies.length === 0 && (
              <div className="empty-state">
                <h2>No movies found</h2>
                <p>Try another title or genre.</p>
                <button onClick={() => { setSearch(''); setGenre('All'); }}>Clear filters</button>
              </div>
            )}
          </div>
        </main>
      )}

      {view === 'booking' && selectedMovie && (
        <main className="page booking-page">
          <button className="back" onClick={() => setView('movies')}>← Back to movies</button>
          <div className="booking-heading">
            <div>
              <span className="eyebrow">{selectedMovie.genre}</span>
              <h1>{selectedMovie.title}</h1>
            </div>
            <p>{selectedMovie.durationHours} hours</p>
          </div>

          <div className="booking-progress" aria-label="Booking progress">
            <span className="complete">1. Movie</span>
            <span className={selectedShow ? 'complete' : 'current'}>2. Show</span>
            <span className={selectedShow ? 'current' : ''}>3. Seats</span>
            <span>4. Payment</span>
          </div>

          <div className="section-heading">
            <h3>Select show</h3>
            <span>{shows.length} available</span>
          </div>
          <div className="show-list">
            {shows.map(show => (
              <button className={selectedShow?.id === show.id ? 'show active' : 'show'}
                key={show.id} onClick={() => openShow(show)}>
                <strong>{show.theatre.name}</strong>
                <span>{show.theatre.location}</span>
                <b>{new Date(show.startTime).toLocaleString([], { weekday: 'short', hour: '2-digit', minute: '2-digit' })}</b>
              </button>
            ))}
            {shows.length === 0 && <p className="no-shows">No shows are available for this movie.</p>}
          </div>

          {selectedShow && (
            <div className="seat-layout">
              <div className="seat-legend" aria-label="Seat status">
                <span><i className="legend available" />Available</span>
                <span><i className="legend chosen" />Selected</span>
                <span><i className="legend booked" />Booked</span>
              </div>
              {categories.map(category => (
                <section key={category}>
                  <h3>{category === 'BALCONY' ? 'Balcony' : category === 'PREMIUM' ? 'Premium' : 'Normal'}</h3>
                  <div className="seat-row">
                    {seats.filter(seat => seat.category === category).map(seat => (
                      <button
                        key={seat.id}
                        className={`seat ${seat.booked ? 'booked' : ''} ${chosenSeats.includes(seat.seatNumber) ? 'chosen' : ''}`}
                        onClick={() => toggleSeat(seat)}
                        disabled={seat.booked}
                        title={seat.seatNumber}>
                        {seat.seatNumber}
                      </button>
                    ))}
                  </div>
                </section>
              ))}
              <div className="screen">SCREEN</div>
              <div className="checkout">
                <div>
                  <span>Selected seats</span>
                  <strong>{chosenSeats.join(', ') || 'None'}</strong>
                </div>
                <div className="payment-buttons">
                  {['GPAY', 'PHONEPE', 'PAYTM', 'CREDIT_CARD', 'DEBIT_CARD'].map(method => (
                    <button
                      key={method}
                      onClick={() => openPayment(method)}
                      disabled={chosenSeats.length === 0}>
                      {method.replace('_', ' ')}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}
        </main>
      )}

      {view === 'history' && (
        <main className="page">
          <h1>My bookings</h1>
          <div className="history-list">
            {history.map(item => (
              <article className="history-card" key={item.id}>
                <div>
                  <span>{item.status}</span>
                  <h2>{item.showTime.movie.title}</h2>
                  <p>{item.showTime.theatre.name} · {new Date(item.showTime.startTime).toLocaleString()}</p>
                </div>
                <strong>₹{item.totalAmount}</strong>
              </article>
            ))}
            {history.length === 0 && <p>No bookings yet.</p>}
          </div>
        </main>
      )}

      <button
        className={`chat-launcher ${chatOpen ? 'open' : ''}`}
        onClick={openChat}
        aria-label={chatOpen ? 'Close ticket assistant' : 'Open ticket assistant'}
        aria-expanded={chatOpen}>
        <span aria-hidden="true">{chatOpen ? '×' : '◎'}</span>
      </button>

      {chatOpen && (
        <aside className="chat-drawer" aria-label="Ticket assistant">
          <header className="chat-header">
            <div className="chat-agent">
              <div className="chat-agent-avatar" aria-hidden="true">R</div>
              <div>
                <strong>Reserve Assistant</strong>
                <span><i /> Online</span>
              </div>
            </div>
            <button onClick={clearChat} title="Clear chat" aria-label="Clear chat">Clear</button>
          </header>

          <div className="chat-messages" aria-live="polite">
            {chatMessages.length === 0 && (
              <div className="chat-welcome">
                <div className="chat-welcome-icon" aria-hidden="true">◎</div>
                <h2>How can I help?</h2>
                <p>Ask about movies, shows, theatres, seats, prices, or bookings.</p>
              </div>
            )}
            {chatMessages.map((item, index) => (
              <div
                className={`chat-message ${item.sender === 'USER' ? 'user' : 'assistant'}`}
                key={`${item.sender}-${index}`}>
                {item.sender === 'ASSISTANT' && (
                  <div className="message-avatar" aria-hidden="true">R</div>
                )}
                <div className="message-bubble">{item.message}</div>
              </div>
            ))}
            {chatLoading && (
              <div className="chat-message assistant">
                <div className="message-avatar" aria-hidden="true">R</div>
                <div className="message-bubble typing" aria-label="Assistant is typing">
                  <i /><i /><i />
                </div>
              </div>
            )}
          </div>

          {chatSuggestions.length > 0 && (
            <div className="chat-suggestions" aria-label="Suggested questions">
              {chatSuggestions.map(suggestion => (
                <button
                  key={suggestion}
                  onClick={() => sendChat(suggestion)}
                  disabled={chatLoading}>
                  {suggestion}
                </button>
              ))}
            </div>
          )}

          <form
            className="chat-compose"
            onSubmit={event => {
              event.preventDefault();
              sendChat();
            }}>
            <input
              value={chatInput}
              onChange={event => setChatInput(event.target.value)}
              placeholder="Ask about tickets..."
              maxLength={500}
              aria-label="Chat message"
            />
            <button type="submit" disabled={!chatInput.trim() || chatLoading} aria-label="Send message">
              →
            </button>
          </form>
        </aside>
      )}
    </div>
  );
}

function Auth({ view, setView, saveAuth }) {
  const [form, setForm] = useState({ username: '', email: '', phone: '', password: '' });
  const [error, setError] = useState('');

  const submit = async event => {
    event.preventDefault();
    setError('');
    const register = view === 'register';
    const body = register ? form : { email: form.email, password: form.password };
    const response = await fetch(`${API}/auth/${register ? 'register' : 'login'}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body)
    });
    const data = await response.json();
    if (!response.ok) {
      setError(data.detail || data.message || 'Authentication failed');
      return;
    }
    saveAuth(data);
  };

  return (
    <main className="auth-page">
      <section className="auth-banner">
        <span>ReserveMyTicket</span>
        <h1>Every great story deserves a big screen.</h1>
      </section>
      <section className="auth-card">
        <h2>{view === 'register' ? 'Create account' : 'Welcome back'}</h2>
        {error && <div className="error">{error}</div>}
        <form onSubmit={submit}>
          {view === 'register' && (
            <>
              <label>Username<input value={form.username} onChange={e => setForm({ ...form, username: e.target.value })} required /></label>
              <label>Phone<input value={form.phone} onChange={e => setForm({ ...form, phone: e.target.value })} pattern="[0-9]{10}" required /></label>
            </>
          )}
          <label>Email<input type="email" value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} required /></label>
          <label>Password<input type="password" value={form.password} onChange={e => setForm({ ...form, password: e.target.value })} minLength={8} required /></label>
          <button type="submit">{view === 'register' ? 'Register' : 'Login'}</button>
        </form>
        <p>
          {view === 'register' ? 'Already have an account?' : 'New here?'}
          <button onClick={() => setView(view === 'register' ? 'login' : 'register')}>
            {view === 'register' ? ' Login' : ' Register'}
          </button>
        </p>
      </section>
    </main>
  );
}

createRoot(document.getElementById('root')).render(<App />);
