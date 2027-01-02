DROP table if EXISTS public.sagalog;

CREATE TABLE public.sagalog (
	id char(36) NOT NULL,
	state int NOT NULL,
	orderinfo text NOT NULL,                  -- the order as JSON, so that the saga can be resumed
	detail text,
	created_at timestamp WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
	updated_at timestamp WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
	CONSTRAINT sagalog_pkey PRIMARY KEY (id)
);
