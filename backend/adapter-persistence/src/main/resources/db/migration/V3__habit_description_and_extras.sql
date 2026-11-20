-- Descrição opcional do hábito e a opção "permitir extras" (passar da meta ou do limite).
ALTER TABLE habits ADD COLUMN description text NOT NULL DEFAULT '';
ALTER TABLE habits ADD COLUMN allow_extra boolean NOT NULL DEFAULT false;
