import { useState } from 'react';
import { UserAvatar } from '../../components/UserAvatar';
import { MAX_COMMENT_LENGTH } from './commentService';

export function CommentForm({ currentUser, onSubmit }) {
  const [content, setContent] = useState('');
  const [validationError, setValidationError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const trimmedLength = content.trim().length;
  const rawLength = content.length;

  async function handleSubmit(e) {
    e.preventDefault();
    if (isSubmitting) return;

    const trimmed = content.trim();
    if (!trimmed) {
      setValidationError('Comment cannot be empty.');
      return;
    }
    if (trimmed.length > MAX_COMMENT_LENGTH) {
      setValidationError(`Comment cannot exceed ${MAX_COMMENT_LENGTH} characters.`);
      return;
    }

    setValidationError(null);
    setIsSubmitting(true);
    try {
      await onSubmit(trimmed);
      setContent('');
    } catch (err) {
      const fieldMsg = err?.details?.content;
      setValidationError(fieldMsg || err?.message || 'Failed to post comment.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex items-start gap-3">
      <UserAvatar
        username={currentUser?.username || 'You'}
        role={currentUser?.role || 'USER'}
      />
      <div className="flex-1 space-y-2">
        <label htmlFor="new-comment-input" className="sr-only">
          Write a comment
        </label>
        <textarea
          id="new-comment-input"
          rows={3}
          value={content}
          onChange={(e) => {
            setContent(e.target.value);
            if (validationError) setValidationError(null);
          }}
          placeholder="Write a comment..."
          disabled={isSubmitting}
          className="w-full resize-y rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20 disabled:bg-slate-50"
        />

        {validationError && (
          <p role="alert" className="text-xs font-medium text-red-600">
            {validationError}
          </p>
        )}

        <div className="flex flex-wrap items-center justify-between gap-2">
          <span
            className={`text-xs ${
              trimmedLength > MAX_COMMENT_LENGTH ? 'font-semibold text-red-600' : 'text-slate-500'
            }`}
          >
            {rawLength}/{MAX_COMMENT_LENGTH} characters
          </span>

          <button
            type="submit"
            disabled={isSubmitting || trimmedLength === 0}
            className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50 cursor-pointer"
          >
            {isSubmitting && (
              <span
                className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-white border-t-transparent"
                aria-hidden="true"
              />
            )}
            {isSubmitting ? 'Posting...' : 'Post Comment'}
          </button>
        </div>
      </div>
    </form>
  );
}
