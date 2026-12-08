import { useCallback, useEffect, useState } from 'react';
import { useSelector } from 'react-redux';
import { ErrorBanner } from '../../components/ErrorBanner';
import { CommentForm } from './CommentForm';
import { CommentList } from './CommentList';
import {
  createTicketComment,
  deleteTicketComment,
  fetchTicketComments,
  replyToTicketComment,
  updateTicketComment,
} from './commentService';

export function TicketComments({ ticketId }) {
  const currentUser = useSelector((state) => state.auth.user);

  const [commentsData, setCommentsData] = useState({
    totalComments: 0,
    page: 0,
    size: 20,
    totalTopLevelComments: 0,
    totalPages: 0,
    comments: [],
  });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadComments = useCallback(
    async (targetPage = page) => {
      if (!ticketId) return;
      setLoading(true);
      setError(null);
      try {
        const data = await fetchTicketComments(ticketId, targetPage, 20);
        setCommentsData(data);
      } catch (err) {
        setError(err);
      } finally {
        setLoading(false);
      }
    },
    [ticketId, page]
  );

  useEffect(() => {
    let active = true;
    async function fetchInitial() {
      if (!ticketId) return;
      setLoading(true);
      setError(null);
      try {
        const data = await fetchTicketComments(ticketId, page, 20);
        if (active) setCommentsData(data);
      } catch (err) {
        if (active) setError(err);
      } finally {
        if (active) setLoading(false);
      }
    }
    fetchInitial();
    return () => {
      active = false;
    };
  }, [ticketId, page]);

  async function handleAddComment(content) {
    setError(null);
    await createTicketComment(ticketId, content);
    await loadComments(page);
  }

  async function handleReply(parentCommentId, content) {
    setError(null);
    await replyToTicketComment(ticketId, parentCommentId, content);
    await loadComments(page);
  }

  async function handleEdit(commentId, content) {
    setError(null);
    await updateTicketComment(ticketId, commentId, content);
    await loadComments(page);
  }

  async function handleDelete(commentId) {
    setError(null);
    await deleteTicketComment(ticketId, commentId);
    await loadComments(page);
  }

  return (
    <section
      aria-labelledby="ticket-comments-heading"
      className="rounded-xl border border-slate-200 bg-white p-5 sm:p-6 shadow-sm space-y-6"
    >
      <div className="flex items-center justify-between border-b border-slate-100 pb-4">
        <h2 id="ticket-comments-heading" className="text-lg font-bold text-slate-900">
          Discussion / Comments{' '}
          <span className="ml-1 inline-flex items-center rounded-full bg-slate-100 px-2.5 py-0.5 text-sm font-semibold text-slate-700">
            {commentsData.totalComments}
          </span>
        </h2>

        <button
          type="button"
          onClick={() => loadComments(page)}
          disabled={loading}
          className="text-xs font-medium text-indigo-600 hover:text-indigo-700 disabled:opacity-50 cursor-pointer"
        >
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </div>

      <ErrorBanner error={error} onDismiss={() => setError(null)} />

      <CommentForm currentUser={currentUser} onSubmit={handleAddComment} />

      <div className="border-t border-slate-100 pt-5">
        {loading ? (
          <div className="flex items-center justify-center py-8 text-sm text-slate-500">
            <span
              className="mr-2 h-4 w-4 animate-spin rounded-full border-2 border-indigo-600 border-t-transparent"
              aria-hidden="true"
            />
            Loading comments...
          </div>
        ) : (
          <CommentList
            comments={commentsData.comments}
            currentUser={currentUser}
            onReply={handleReply}
            onEdit={handleEdit}
            onDelete={handleDelete}
          />
        )}
      </div>

      {commentsData.totalPages > 1 && (
        <div className="flex items-center justify-between border-t border-slate-100 pt-4 text-xs text-slate-600">
          <span>
            Page {commentsData.page + 1} of {commentsData.totalPages}
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={page <= 0 || loading}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="rounded-md border border-slate-300 px-3 py-1 font-medium hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={page + 1 >= commentsData.totalPages || loading}
              onClick={() => setPage((p) => p + 1)}
              className="rounded-md border border-slate-300 px-3 py-1 font-medium hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      )}
    </section>
  );
}
