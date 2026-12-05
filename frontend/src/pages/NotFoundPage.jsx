import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <div className="page-loader">
      <div>
        <h1>Page not found</h1>
        <Link to="/offers" className="btn btn-primary">
          Go to offers
        </Link>
      </div>
    </div>
  );
}
