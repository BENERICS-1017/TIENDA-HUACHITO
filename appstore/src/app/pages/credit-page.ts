import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-credit-page",
  imports: [CommonModule, FormsModule],
  templateUrl: "./credit-page.html",
})
export class CreditPage {
  readonly state = injectPageState();
}
