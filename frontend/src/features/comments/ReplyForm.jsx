import { useState } from 'react';
import { UserAvatar } from '../../components/UserAvatar';
import { MAX_COMMENT_LENGTH } from './commentService';

export function ReplyForm({ currentUser, parentAuthor, onSubmit, onCancel }) {
  const [content, setContent] = useState('');
  const [validationError, setValidationError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const trimmedLength = content.trim().length;

  async function handleSubmit(e) {
    e.preventDefault();
    if (isSubmitting) return;

    const trimmed = content.trim();
    if (!trimmed) {
      setValidationError('Reply cannot be empty.');
      return;
    }
    if (trimmed.length > MAX_COMMENT_LENGTH) {
      setValidationError(`Reply cannot exceed ${MAX_COMMENT_LENGTH} characters.`);
      return;
    }

    setValidationError(null);
    setIsSubmitting(true);
    try {
      await onSubmit(trimmed);
      setContent('');
    } catch (err) {
      const fieldMsg = err?.details?.content;
      setValidationError(fieldMsg || err?.message || 'Failed to post reply.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="mt-3 flex items-start gap-2.5">
      <UserAvatar
        username={currentUser?.username || 'You'}
        role={currentUser?.role || 'USER'}
        size="sm"
      />
      <div className="flex-1 space-y-2">
        <textarea
          rows={2}
          autoFocus
          value={content}
          onChange={(e) => {
            setContent(e.target.value);
            if (validationError) setValidationError(null);
          }}
          placeholder={`Reply to ${parentAuthor || 'comment'}...`}
          disabled={isSubmitting}
          className="w-full resize-y rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-900 placeholder:text-slate-400 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20 disabled:bg-slate-50"
        />

        {validationError && (
          <p role="alert" className="text-xs font-medium text-red-600">
            {validationError}
          </p>
        )}

        <div className="flex items-center justify-between gap-2">
          <span
            className={`text-xs ${
              trimmedLength > MAX_COMMENT_LENGTH ? 'font-semibold text-red-600' : 'text-slate-500'
            }`}
          >
            {content.length}/{MAX_COMMENT_LENGTH}
          </span>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onCancel}
              disabled={isSubmitting}
              className="rounded-md px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting || trimmedLength === 0}
              className="inline-flex items-center gap-1.5 rounded-md bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50 cursor-pointer"
            >
              {isSubmitting ? 'Replying...' : 'Reply'}
            </button>
          </div>
        </div>
      </div>
    </form>
  );
}
