-- Why is a promo code refused? This only reads. It changes nothing.
-- Write the code instead of YOUR-CODE in the next line (do not save real codes in this file: it is public).
with wanted as (select 'YOUR-CODE'::text as code),
clean as (
    select p.id::text as id, p.code, p.discount, p.is_active,
           to_jsonb(p) ->> 'language' as language,
           upper(regexp_replace(p.code, '[[:space:]\u00A0\u200B-\u200F\uFEFF]', '', 'g')) as clean_code
    from public.promo_codes p
)
select c.id,
       '[' || c.code || ']' as code_in_table,
       c.discount,
       c.is_active,
       case
           when c.is_active is not true then 'PROBLEM: is_active is not set to true'
           when c.code <> c.clean_code then 'PROBLEM: the code has a space, a hidden character or small letters'
           when c.discount is null or c.discount <= 0 then 'PROBLEM: the discount is empty or 0'
           when c.language is null then 'PROBLEM: the language is empty'
           when count(*) over () > 1 then 'PROBLEM: this code is in the table more than once'
           else 'The code itself is fine'
       end as result,
       (select string_agg(coalesce(nullif(pr.full_name, ''), pr.email), ', ')
          from public.profiles pr
         where to_jsonb(pr.used_promos) ? c.id) as already_used_by
from clean c, wanted w
where c.clean_code = w.code;
