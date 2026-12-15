import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-purchase-page",
  imports: [CommonModule, FormsModule],
  templateUrl: "./purchase-page.html",
})
export class PurchasePage {
  readonly state = injectPageState();
}
