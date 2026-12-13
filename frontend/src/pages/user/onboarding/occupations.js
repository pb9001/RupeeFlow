import { GraduationCap, BriefcaseBusiness, Store, Laptop, Shapes } from 'lucide-react'

export const occupations = {
  STUDENT: {
    label: 'Student', icon: GraduationCap, detail: 'Managing money while studying.',
    sources: ['Pocket Money', 'Scholarship', 'Part-time Income'],
    suggestions: ['Education', 'Food', 'Travel', 'Saving Challenges', 'Daily Allowance'],
  },
  PROFESSIONAL: {
    label: 'Working Professional', icon: BriefcaseBusiness, detail: 'Planning around a regular salary.',
    sources: ['Salary', 'Bonus', 'Additional Income'],
    suggestions: ['Salary', 'Rent', 'Monthly Budgets', 'Bills', 'Savings Goals'],
  },
  BUSINESS_OWNER: {
    label: 'Business Owner', icon: Store, detail: 'Organizing personal and business income.',
    sources: ['Business Income'],
    suggestions: ['Income Tracking', 'Expense Management', 'Financial Analytics', 'Reports'],
  },
  FREELANCER: {
    label: 'Freelancer / Self-employed', icon: Laptop, detail: 'Working independently or by project.',
    sources: ['Freelance Income', 'Project Payments'],
    suggestions: ['Irregular Income Tracking', 'Budgets', 'Savings Goals', 'Financial Analytics'],
  },
  OTHER: {
    label: 'Other', icon: Shapes, detail: 'Choose a different occupation or income pattern.',
    sources: ['Other Income'],
    suggestions: ['Expense Tracking', 'Monthly Budgets', 'Savings Goals'],
  },
}
